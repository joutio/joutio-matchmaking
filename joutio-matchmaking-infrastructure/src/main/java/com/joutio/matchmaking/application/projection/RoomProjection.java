package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.application.service.RoomsByPlayerService;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomReminderRules;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomResponse;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Projection read-only de la salle. Tous les états terminaux (partie créée, refusée, annulée, expirée, échouée) sont
 * conservés le temps de la rétention, puis supprimés sur {@code RoomPurgedEvent}.
 *
 * <p>Chaque écriture porte la séquence de l'événement ({@code version}). Un changement public émet au commit la
 * salle entière ({@link RoomResponse}) à ses abonnés ({@link GetRoomQuery}) ; les étapes internes n'avancent que la
 * version. Une salle qui entre dans la liste d'un joueur ou en sort la change ({@link RoomsByPlayerService}).</p>
 */
@Component
@ProcessingGroup("room-projection")
public class RoomProjection {

    private final RoomRepositoryPort roomRepositoryPort;
    private final RoomsByPlayerService roomsByPlayer;
    private final QueryUpdateEmitter emitter;

    public RoomProjection(RoomRepositoryPort roomRepositoryPort, RoomsByPlayerService roomsByPlayer,
                          QueryUpdateEmitter emitter) {
        this.roomRepositoryPort = roomRepositoryPort;
        this.roomsByPlayer = roomsByPlayer;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomCreatedEvent event, @SequenceNumber long sequence) {
        Room room = save(sequence, Room.builder()
                .roomId(event.roomId())
                .topicId(event.topicId())
                .initiatorId(event.initiatorId())
                .opponentId(event.opponentId())
                .vsBot(event.vsBot())
                .origin(event.origin())
                .sourceGameId(event.sourceGameId())
                .status(event.status())
                .createdAt(event.createdAt())
                .expiresAt(event.expiresAt())
                .remindableAt(event.status() == RoomStatus.INVITED
                        ? RoomReminderRules.nextReminderAt(RoomReminderStage.INVITATION, event.createdAt())
                        : null)
                .updatedAt(event.createdAt())
                .build());
        roomsByPlayer.added(Arrays.asList(room.initiatorId(), room.opponentId()), room, event.createdAt());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomAcceptedEvent event, @SequenceNumber long sequence) {
        update(event.roomId(), sequence, event.acceptedAt(), room -> room.toBuilder()
                .status(RoomStatus.WAITING_PLAYERS)
                .expiresAt(event.expiresAt())
                .remindableAt(null)
                .build());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomDeclinedEvent event, @SequenceNumber long sequence) {
        close(event.roomId(), sequence, event.declinedAt(), RoomStatus.DECLINED, null);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomRemindedEvent event, @SequenceNumber long sequence) {
        if (event.stage() != RoomReminderStage.INVITATION) {
            version(event.roomId(), sequence);
            return;
        }
        update(event.roomId(), sequence, event.remindedAt(), room -> room.toBuilder()
                .remindableAt(event.remindableAt())
                .build());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomEnteredEvent event, @SequenceNumber long sequence) {
        Optional<Room> before = roomRepositoryPort.findById(event.roomId());
        Room after = update(event.roomId(), sequence, event.enteredAt(), room -> {
            boolean isInitiator = event.playerId().equals(room.initiatorId());
            String participantId = !isInitiator && room.participantId() == null
                    ? event.playerId()
                    : room.participantId();
            return room.toBuilder()
                    .participantId(participantId)
                    .initiatorPresent(room.initiatorPresent() || isInitiator)
                    .participantPresent(room.participantPresent()
                            || (!isInitiator && event.playerId().equals(participantId)))
                    .build();
        });
        // Un premier venu par le lien entre dans la salle : elle rejoint sa liste.
        if (after != null && before.map(Room::participantId).isEmpty() && after.participantId() != null
                && !after.participantId().equals(after.opponentId())) {
            roomsByPlayer.added(List.of(after.participantId()), after, event.enteredAt());
        }
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomAllPlayersPresentEvent event, @SequenceNumber long sequence) {
        preparing(event.roomId(), sequence, event.presentAt(), RoomStatus.FETCHING_PLAYERS);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomPlayersLoadedEvent event, @SequenceNumber long sequence) {
        preparing(event.roomId(), sequence, event.loadedAt(), RoomStatus.FETCHING_PLAYED_QUESTIONS);
    }

    /** Historique des questions jouées résolu : le tirage filtré peut démarrer. */
    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomPlayedQuestionsLoadedEvent event, @SequenceNumber long sequence) {
        preparing(event.roomId(), sequence, event.loadedAt(), RoomStatus.FETCHING_QUESTIONS);
    }

    /** Fin de préparation : la saga lance la création de la partie. */
    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomQuestionsLoadedEvent event, @SequenceNumber long sequence) {
        preparing(event.roomId(), sequence, event.loadedAt(), RoomStatus.CREATING_GAME);
    }

    /** Le service game a accusé la création : le {@code gameId} est exposé avant la clôture. */
    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomGameCreatedEvent event, @SequenceNumber long sequence) {
        update(event.roomId(), sequence, event.gameCreatedAt(), room -> room.toBuilder()
                .status(RoomStatus.GAME_CREATED)
                .gameId(event.gameId())
                .build());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomLeftEvent event, @SequenceNumber long sequence) {
        update(event.roomId(), sequence, event.leftAt(), room -> room.toBuilder()
                .initiatorPresent(room.initiatorPresent()
                        && !event.playerId().equals(room.initiatorId()))
                .participantPresent(room.participantPresent()
                        && !event.playerId().equals(room.participantId()))
                .build());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomCancelledEvent event, @SequenceNumber long sequence) {
        close(event.roomId(), sequence, event.cancelledAt(), RoomStatus.CANCELLED, null);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomCompletedEvent event, @SequenceNumber long sequence) {
        close(event.roomId(), sequence, event.completedAt(), RoomStatus.COMPLETED, event.gameId());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomFailedEvent event, @SequenceNumber long sequence) {
        close(event.roomId(), sequence, event.failedAt(), RoomStatus.FAILED, null);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomExpiredEvent event, @SequenceNumber long sequence) {
        close(event.roomId(), sequence, event.expiredAt(), RoomStatus.EXPIRED, null);
    }

    /** Disponibilité du sujet confirmée : étape interne, seule la version avance. */
    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomTopicAvailabilityConfirmedEvent event, @SequenceNumber long sequence) {
        version(event.roomId(), sequence);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomPurgedEvent event) {
        roomRepositoryPort.deleteById(event.roomId());
    }

    private void preparing(String roomId, long sequence, Instant at, RoomStatus status) {
        update(roomId, sequence, at, room -> room.toBuilder().status(status).build());
    }

    /** État terminal : la salle sort de la liste de chacun de ses joueurs. */
    private void close(String roomId, long sequence, Instant at, RoomStatus status, String gameId) {
        Room room = update(roomId, sequence, at, current -> current.toBuilder()
                .status(status)
                .gameId(gameId == null ? current.gameId() : gameId)
                .build());
        if (room != null) {
            roomsByPlayer.removed(Arrays.asList(room.initiatorId(), room.opponentId(), room.participantId()),
                    roomId, at);
        }
    }

    /** Événement interne : la salle n'émet rien, seule sa version avance. */
    private void version(String roomId, long sequence) {
        roomRepositoryPort.findById(roomId).ifPresent(room -> save(sequence, room));
    }

    /** Écrit la salle transformée, puis émet sa valeur entière au commit ; {@code null} si elle n'existe pas. */
    private Room update(String roomId, long sequence, Instant at, UnaryOperator<Room> transform) {
        return roomRepositoryPort.findById(roomId).map(room -> {
            Room saved = save(sequence, transform.apply(room).toBuilder().updatedAt(at).build());
            emitter.emit(GetRoomQuery.class, query -> query.roomId().equals(roomId), RoomResponse.of(saved));
            return saved;
        }).orElse(null);
    }

    private Room save(long sequence, Room room) {
        Room versioned = room.toBuilder().version(sequence).build();
        roomRepositoryPort.save(versioned);
        return versioned;
    }
}
