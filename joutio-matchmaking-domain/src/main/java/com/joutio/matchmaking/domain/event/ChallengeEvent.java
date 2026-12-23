package com.joutio.matchmaking.domain.event;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Faits d'un défi : envoi, réponse de l'adversaire, relance, ouverture de son salon, fin. Chacun porte les deux joueurs : les consommateurs
 * (inbox, compteurs) ne relisent pas le défi.
 */
public sealed interface ChallengeEvent extends DomainEvent {

    ChallengeIdentifier challengeId();

    PlayerIdentifier challengerId();

    PlayerIdentifier opponentId();

    /** Défi lancé, ou revanche si {@code sourceGameId} est présent ; réponse attendue avant {@code expiresAt}. */
    record ChallengeIssuedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            @Nullable GameIdentifier sourceGameId,
            Instant expiresAt,
            Instant issuedAt
    ) implements ChallengeEvent {
    }

    /** L'adversaire accepte : le salon des deux joueurs se prépare. */
    record ChallengeAcceptedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            @Nullable GameIdentifier sourceGameId,
            Instant acceptedAt
    ) implements ChallengeEvent {
    }

    /** Le salon {@code roomId} existe : il réunit les deux joueurs du défi. */
    record ChallengeRoomOpenedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            RoomIdentifier roomId,
            Instant openedAt
    ) implements ChallengeEvent {
    }

    /** Le salon du défi accepté n'a pas pu être ouvert. */
    record ChallengeFailedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            Instant failedAt
    ) implements ChallengeEvent {
    }

    record ChallengeDeclinedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            Instant declinedAt
    ) implements ChallengeEvent {
    }

    /** Le lanceur renvoie son défi ; prochaine relance à {@code remindableAt}. */
    record ChallengeRemindedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            @Nullable GameIdentifier sourceGameId,
            Instant expiresAt,
            Instant remindedAt,
            Instant remindableAt
    ) implements ChallengeEvent {
    }

    record ChallengeCancelledEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            ChallengeCancelReason reason,
            Instant cancelledAt
    ) implements ChallengeEvent {
    }

    /** Sans réponse avant l'échéance. */
    record ChallengeExpiredEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            Instant expiredAt
    ) implements ChallengeEvent {
    }

    /** Purge après rétention : l'agrégat est supprimé, la projection supprime sa ligne. */
    record ChallengePurgedEvent(
            ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            Instant purgedAt
    ) implements ChallengeEvent {
    }
}
