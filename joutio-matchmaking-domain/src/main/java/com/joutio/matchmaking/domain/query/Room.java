package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import lombok.Builder;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Une salle, servie telle quelle à ses joueurs ({@code GetRoomQuery}) puis tenue à jour par ses {@link RoomEvent} : la
 * projection et le client appliquent les mêmes faits ({@link #apply}).
 *
 * @param participants  l'initiateur d'abord, puis l'invité (nommé à la création ou entré par le lien)
 * @param botDifficulty niveau du bot d'un entraînement
 * @param sourceGameId  partie terminée d'origine d'une revanche
 * @param expiresAt     échéance de l'étape en cours (réponse à l'invitation, puis attente des joueurs)
 * @param remindableAt  prochaine relance possible d'une invitation, sinon {@code null}
 * @param failureReason motif d'un échec de préparation ({@code FAILED})
 * @param version       séquence du dernier fait appliqué
 */
@QueryModel
@Builder(toBuilder = true)
public record Room(
        RoomIdentifier roomId,
        TopicIdentifier topicId,
        RoomOrigin origin,
        @Nullable BotDifficulty botDifficulty,
        @Nullable GameIdentifier sourceGameId,
        RoomStatus status,
        List<RoomParticipant> participants,
        @Nullable GameIdentifier gameId,
        Instant createdAt,
        Instant expiresAt,
        @Nullable Instant remindableAt,
        @Nullable RoomFailureReason failureReason,
        Instant updatedAt,
        long version
) {

    public Room {
        participants = List.copyOf(participants);
    }

    /** La salle à sa création. */
    public static Room created(RoomEvent.RoomCreatedEvent event, long version) {
        List<RoomParticipant> participants = new ArrayList<>();
        participants.add(new RoomParticipant(event.initiatorId(), RoomParticipantRole.INITIATOR, false, null));
        if (event.inviteeId() != null) {
            participants.add(new RoomParticipant(event.inviteeId(), RoomParticipantRole.INVITEE, false, null));
        }
        Instant remindableAt = null;
        if (event.status() == RoomStatus.INVITED) {
            remindableAt = RoomRules.nextReminderAt(RoomReminderStage.INVITATION, event.createdAt());
        }
        return Room.builder()
                .roomId(event.roomId())
                .topicId(event.topicId())
                .origin(event.origin())
                .botDifficulty(event.botDifficulty())
                .sourceGameId(event.sourceGameId())
                .status(event.status())
                .participants(participants)
                .createdAt(event.createdAt())
                .expiresAt(event.expiresAt())
                .remindableAt(remindableAt)
                .updatedAt(event.createdAt())
                .version(version)
                .build();
    }

    /** L'initiateur de la salle. */
    public PlayerIdentifier initiatorId() {
        return participants.getFirst().playerId();
    }

    /** Vrai si le joueur est dans la salle, présent ou non. */
    public boolean includes(PlayerIdentifier playerId) {
        for (RoomParticipant participant : participants) {
            if (participant.playerId().equals(playerId)) {
                return true;
            }
        }
        return false;
    }

    /** La salle après {@code event}, de séquence {@code version}. */
    public Room apply(RoomEvent event, long version) {
        Room next = switch (event) {
            case RoomEvent.RoomCreatedEvent created -> created(created, version);
            case RoomEvent.RoomAcceptedEvent accepted -> toBuilder()
                    .status(RoomStatus.WAITING_PLAYERS)
                    .expiresAt(accepted.expiresAt())
                    .remindableAt(null)
                    .updatedAt(accepted.acceptedAt())
                    .build();
            case RoomEvent.RoomDeclinedEvent declined -> withStatus(RoomStatus.DECLINED, declined.declinedAt());
            case RoomEvent.RoomRemindedEvent reminded -> reminded(reminded);
            case RoomEvent.RoomEnteredEvent entered -> entered(entered);
            case RoomEvent.RoomLeftEvent left -> withParticipant(left.playerId(), RoomParticipant::left)
                    .toBuilder()
                    .updatedAt(left.leftAt())
                    .build();
            case RoomEvent.RoomAllPlayersPresentEvent present ->
                    withStatus(RoomStatus.FETCHING_PLAYERS, present.presentAt());
            case RoomEvent.RoomPlayersLoadedEvent loaded ->
                    withStatus(RoomStatus.FETCHING_PLAYED_QUESTIONS, loaded.loadedAt());
            case RoomEvent.RoomPlayedQuestionsLoadedEvent loaded ->
                    withStatus(RoomStatus.FETCHING_QUESTIONS, loaded.loadedAt());
            case RoomEvent.RoomQuestionsLoadedEvent loaded -> withStatus(RoomStatus.CREATING_GAME, loaded.loadedAt());
            case RoomEvent.RoomTopicAvailableEvent available -> toBuilder().updatedAt(available.checkedAt()).build();
            case RoomEvent.RoomGameCreatedEvent created -> withStatus(RoomStatus.GAME_CREATED, created.gameCreatedAt())
                    .toBuilder()
                    .gameId(created.gameId())
                    .build();
            case RoomEvent.RoomCancelledEvent cancelled -> withStatus(RoomStatus.CANCELLED, cancelled.cancelledAt());
            case RoomEvent.RoomCompletedEvent completed -> withStatus(RoomStatus.COMPLETED, completed.completedAt())
                    .toBuilder()
                    .gameId(completed.gameId())
                    .build();
            case RoomEvent.RoomFailedEvent failed -> withStatus(RoomStatus.FAILED, failed.failedAt())
                    .toBuilder()
                    .failureReason(failed.reason())
                    .build();
            case RoomEvent.RoomExpiredEvent expired -> withStatus(RoomStatus.EXPIRED, expired.expiredAt());
            case RoomEvent.RoomPurgedEvent _ -> this;
        };
        return next.toBuilder().version(version).build();
    }

    private Room reminded(RoomEvent.RoomRemindedEvent reminded) {
        if (reminded.stage() == RoomReminderStage.INVITATION) {
            return toBuilder()
                    .remindableAt(reminded.remindableAt())
                    .updatedAt(reminded.remindedAt())
                    .build();
        }
        return withParticipant(reminded.playerId(), participant -> participant.reminded(reminded.remindableAt()))
                .toBuilder()
                .updatedAt(reminded.remindedAt())
                .build();
    }

    /** Le premier venu d'un salon partagé y entre en invité. */
    private Room entered(RoomEvent.RoomEnteredEvent entered) {
        Room room = this;
        if (!includes(entered.playerId())) {
            List<RoomParticipant> withGuest = new ArrayList<>(participants);
            withGuest.add(new RoomParticipant(entered.playerId(), RoomParticipantRole.GUEST, false, null));
            room = toBuilder().participants(withGuest).build();
        }
        return room.withParticipant(entered.playerId(), RoomParticipant::entered)
                .toBuilder()
                .updatedAt(entered.enteredAt())
                .build();
    }

    private Room withParticipant(PlayerIdentifier playerId, UnaryOperator<RoomParticipant> change) {
        List<RoomParticipant> changed = new ArrayList<>();
        for (RoomParticipant participant : participants) {
            if (participant.playerId().equals(playerId)) {
                changed.add(change.apply(participant));
            } else {
                changed.add(participant);
            }
        }
        return toBuilder().participants(changed).build();
    }

    private Room withStatus(RoomStatus next, Instant at) {
        return toBuilder().status(next).updatedAt(at).build();
    }
}
