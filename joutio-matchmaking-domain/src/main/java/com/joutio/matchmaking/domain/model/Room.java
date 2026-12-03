package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.event.RoomEvent;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Une salle, servie telle quelle aux joueurs ({@code GetRoomQuery}) puis tenue à jour par ses {@link RoomEvent} : la
 * projection et le client appliquent les mêmes événements ({@link #apply}). L'identifiant sert de référence de partage
 * ({@code /j/{roomId}}).
 *
 * @param opponentId    invité nommé, {@code null} pour un salon partagé
 * @param participantId second joueur entré, {@code null} sinon
 * @param sourceGameId  partie terminée d'origine d'une revanche
 * @param expiresAt     échéance de l'étape en cours (réponse à l'invitation, puis attente des joueurs)
 * @param remindableAt  prochaine relance possible d'une invitation, sinon {@code null}
 * @param presenceRemindedBy   joueur qui a appelé l'absent en dernier (« wizz »), sinon {@code null}
 * @param presenceRemindableAt prochain appel possible de ce joueur
 * @param failureReason motif d'un échec de préparation ({@code FAILED})
 * @param version       séquence du dernier événement appliqué
 */
@Builder(toBuilder = true)
public record Room(
        String roomId,
        String topicId,
        String initiatorId,
        @Nullable String opponentId,
        @Nullable String participantId,
        @Nullable String gameId,
        boolean vsBot,
        RoomOrigin origin,
        @Nullable String sourceGameId,
        RoomStatus status,
        boolean initiatorPresent,
        boolean participantPresent,
        Instant createdAt,
        Instant expiresAt,
        @Nullable Instant remindableAt,
        @Nullable String presenceRemindedBy,
        @Nullable Instant presenceRemindableAt,
        @Nullable String failureReason,
        Instant updatedAt,
        long version
) {

    /** La salle à sa création. */
    public static Room created(RoomEvent.RoomCreatedEvent event, long version) {
        return Room.builder()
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
                .version(version)
                .build();
    }

    /** La salle après {@code event}, de séquence {@code version}. Les étapes internes n'avancent que la version. */
    public Room apply(RoomEvent event, long version) {
        Room next = switch (event) {
            case RoomEvent.RoomCreatedEvent created -> created(created, version);
            case RoomEvent.RoomAcceptedEvent accepted -> toBuilder()
                    .status(RoomStatus.WAITING_PLAYERS)
                    .expiresAt(accepted.expiresAt())
                    .remindableAt(null)
                    .updatedAt(accepted.acceptedAt())
                    .build();
            case RoomEvent.RoomDeclinedEvent declined -> closed(RoomStatus.DECLINED, null, declined.declinedAt());
            case RoomEvent.RoomRemindedEvent reminded -> reminded.stage() == RoomReminderStage.INVITATION
                    ? toBuilder().remindableAt(reminded.remindableAt()).updatedAt(reminded.remindedAt()).build()
                    : toBuilder().presenceRemindedBy(reminded.playerId())
                            .presenceRemindableAt(reminded.remindableAt()).updatedAt(reminded.remindedAt()).build();
            case RoomEvent.RoomEnteredEvent entered -> entered(entered);
            case RoomEvent.RoomAllPlayersPresentEvent present -> preparing(RoomStatus.FETCHING_PLAYERS,
                    present.presentAt());
            case RoomEvent.RoomPlayersLoadedEvent loaded -> preparing(RoomStatus.FETCHING_PLAYED_QUESTIONS,
                    loaded.loadedAt());
            case RoomEvent.RoomPlayedQuestionsLoadedEvent loaded -> preparing(RoomStatus.FETCHING_QUESTIONS,
                    loaded.loadedAt());
            case RoomEvent.RoomQuestionsLoadedEvent loaded -> preparing(RoomStatus.CREATING_GAME, loaded.loadedAt());
            case RoomEvent.RoomGameCreatedEvent created -> toBuilder()
                    .status(RoomStatus.GAME_CREATED)
                    .gameId(created.gameId())
                    .updatedAt(created.gameCreatedAt())
                    .build();
            case RoomEvent.RoomLeftEvent left -> toBuilder()
                    .initiatorPresent(initiatorPresent && !left.playerId().equals(initiatorId))
                    .participantPresent(participantPresent && !left.playerId().equals(participantId))
                    .updatedAt(left.leftAt())
                    .build();
            case RoomEvent.RoomCancelledEvent cancelled -> closed(RoomStatus.CANCELLED, null, cancelled.cancelledAt());
            case RoomEvent.RoomCompletedEvent completed -> closed(RoomStatus.COMPLETED, completed.gameId(),
                    completed.completedAt());
            case RoomEvent.RoomFailedEvent failed -> closed(RoomStatus.FAILED, null, failed.failedAt()).toBuilder()
                    .failureReason(failed.reason())
                    .build();
            case RoomEvent.RoomExpiredEvent expired -> closed(RoomStatus.EXPIRED, null, expired.expiredAt());
            case RoomEvent.RoomPurgedEvent _, RoomEvent.RoomTopicAvailabilityConfirmedEvent _ -> this;
        };
        return next.toBuilder().version(version).build();
    }

    /** {@code playerId} est un joueur de la salle (initiateur, invité ou participant). */
    public boolean hasPlayer(String playerId) {
        return playerId.equals(initiatorId) || playerId.equals(opponentId) || playerId.equals(participantId);
    }

    private Room entered(RoomEvent.RoomEnteredEvent entered) {
        boolean isInitiator = entered.playerId().equals(initiatorId);
        String participant = !isInitiator && participantId == null ? entered.playerId() : participantId;
        return toBuilder()
                .participantId(participant)
                .initiatorPresent(initiatorPresent || isInitiator)
                .participantPresent(participantPresent || (!isInitiator && entered.playerId().equals(participant)))
                .updatedAt(entered.enteredAt())
                .build();
    }

    private Room preparing(RoomStatus next, Instant at) {
        return toBuilder().status(next).updatedAt(at).build();
    }

    private Room closed(RoomStatus next, @Nullable String finalGameId, Instant at) {
        return toBuilder().status(next).gameId(finalGameId == null ? gameId : finalGameId).updatedAt(at).build();
    }
}
