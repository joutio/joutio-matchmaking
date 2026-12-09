package com.joutio.matchmaking.domain.event;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;

import org.jmolecules.event.types.DomainEvent;
import java.time.Instant;
import java.util.Set;

/** Faits d'une recherche d'appariement. */
public sealed interface MatchmakingEvent extends DomainEvent {

    MatchmakingIdentifier matchmakingId();

    /** La recherche porte ses critères et la couverture du sujet : la saga compare localement. */
    record MatchmakingStartedEvent(
            MatchmakingIdentifier matchmakingId,
            PlayerIdentifier playerId,
            TopicIdentifier topicId,
            Rating rating,
            Set<Language> languages,
            TopicLanguageCoverage topicCoverage,
            ExcludedPlayers excludedPlayers,
            Instant startedAt,
            Instant deadlineAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingMatchedEvent(
            MatchmakingIdentifier matchmakingId,
            PlayerIdentifier opponentId,
            RoomIdentifier roomId,
            Instant matchedAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingCancelledEvent(
            MatchmakingIdentifier matchmakingId,
            MatchmakingCancelReason reason,
            Instant cancelledAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingFailedEvent(
            MatchmakingIdentifier matchmakingId,
            MatchmakingFailureReason reason,
            Instant failedAt
    ) implements MatchmakingEvent {
    }

    /** Fenêtre de recherche écoulée sans adversaire, sans repli bot. */
    record MatchmakingExpiredEvent(
            MatchmakingIdentifier matchmakingId,
            Instant expiredAt
    ) implements MatchmakingEvent {
    }

    /** Purge après rétention : l'agrégat est supprimé, la projection supprime sa ligne. */
    record MatchmakingPurgedEvent(
            MatchmakingIdentifier matchmakingId,
            Instant purgedAt
    ) implements MatchmakingEvent {
    }
}
