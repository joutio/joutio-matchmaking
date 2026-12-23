package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import lombok.Builder;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un défi, servi à ses deux joueurs par la recherche ({@code SearchChallengesQuery}) et poussé entier à chaque
 * changement : la projection y applique les {@link ChallengeEvent} ({@link #apply}).
 *
 * @param sourceGameId partie terminée d'origine d'une revanche
 * @param roomId       salon qui réunit les joueurs, une fois ouvert ({@code ROOM_OPENED})
 * @param cancelReason motif d'une annulation ({@code CANCELLED})
 * @param remindableAt prochaine relance possible tant que le défi est en attente
 * @param version      séquence du dernier fait appliqué
 */
@QueryModel
@Builder(toBuilder = true)
public record Challenge(
        ChallengeIdentifier challengeId,
        PlayerIdentifier challengerId,
        PlayerIdentifier opponentId,
        TopicIdentifier topicId,
        @Nullable GameIdentifier sourceGameId,
        ChallengeStatus status,
        @Nullable RoomIdentifier roomId,
        @Nullable ChallengeCancelReason cancelReason,
        Instant expiresAt,
        @Nullable Instant remindableAt,
        Instant createdAt,
        Instant updatedAt,
        long version
) {

    /** Le défi à son envoi. */
    public static Challenge issued(ChallengeEvent.ChallengeIssuedEvent event, long version) {
        return Challenge.builder()
                .challengeId(event.challengeId())
                .challengerId(event.challengerId())
                .opponentId(event.opponentId())
                .topicId(event.topicId())
                .sourceGameId(event.sourceGameId())
                .status(ChallengeStatus.PENDING)
                .expiresAt(event.expiresAt())
                .remindableAt(ChallengeRules.nextReminderAt(event.issuedAt()))
                .createdAt(event.issuedAt())
                .updatedAt(event.issuedAt())
                .version(version)
                .build();
    }

    /** Le défi après {@code event}, de séquence {@code version}. */
    public Challenge apply(ChallengeEvent event, long version) {
        Challenge next = switch (event) {
            case ChallengeEvent.ChallengeIssuedEvent issued -> issued(issued, version);
            case ChallengeEvent.ChallengeAcceptedEvent accepted -> settled(ChallengeStatus.ACCEPTED, accepted.acceptedAt());
            case ChallengeEvent.ChallengeRoomOpenedEvent opened -> settled(ChallengeStatus.ROOM_OPENED, opened.openedAt())
                    .toBuilder()
                    .roomId(opened.roomId())
                    .build();
            case ChallengeEvent.ChallengeFailedEvent failed -> settled(ChallengeStatus.FAILED, failed.failedAt());
            case ChallengeEvent.ChallengeDeclinedEvent declined -> settled(ChallengeStatus.DECLINED, declined.declinedAt());
            case ChallengeEvent.ChallengeRemindedEvent reminded -> toBuilder()
                    .remindableAt(reminded.remindableAt())
                    .updatedAt(reminded.remindedAt())
                    .build();
            case ChallengeEvent.ChallengeCancelledEvent cancelled ->
                    settled(ChallengeStatus.CANCELLED, cancelled.cancelledAt())
                            .toBuilder()
                            .cancelReason(cancelled.reason())
                            .build();
            case ChallengeEvent.ChallengeExpiredEvent expired -> settled(ChallengeStatus.EXPIRED, expired.expiredAt());
            case ChallengeEvent.ChallengePurgedEvent _ -> this;
        };
        return next.toBuilder().version(version).build();
    }

    /** Vrai si le joueur en est le lanceur ou l'adversaire. */
    public boolean involves(PlayerIdentifier playerId) {
        return challengerId.equals(playerId) || opponentId.equals(playerId);
    }

    private Challenge settled(ChallengeStatus next, Instant at) {
        return toBuilder().status(next).remindableAt(null).updatedAt(at).build();
    }
}
