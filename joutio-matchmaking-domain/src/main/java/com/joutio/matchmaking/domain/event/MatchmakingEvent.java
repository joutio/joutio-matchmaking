package com.joutio.matchmaking.domain.event;

import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

public sealed interface MatchmakingEvent {

    String matchmakingId();

    /** Le ticket porte sa photo de couverture linguistique : la saga compare localement. */
    record MatchmakingStartedEvent(
            String matchmakingId,
            String playerId,
            String topicId,
            int rating,
            Set<Language> languages,
            @Nullable TopicLanguageCoverage topicCoverage,
            @Nullable Set<String> excludedPlayerIds,
            Instant startedAt,
            Instant deadlineAt
    ) implements MatchmakingEvent {
    }

    /** Fenêtre de recherche écoulée sans adversaire : le ticket s'arrête (aucun repli bot). */
    record MatchmakingExpiredEvent(
            String matchmakingId,
            Instant expiredAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingMatchedEvent(
            String matchmakingId,
            String opponentId,
            @Nullable String roomId,
            boolean vsBot,
            Instant matchedAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingCancelledEvent(
            String matchmakingId,
            String reason,
            Instant cancelledAt
    ) implements MatchmakingEvent {
    }

    record MatchmakingFailedEvent(
            String matchmakingId,
            String reason,
            Instant failedAt
    ) implements MatchmakingEvent {
    }

    /** Purge après rétention : l'agrégat est supprimé et la projection supprime sa ligne. */
    record MatchmakingPurgedEvent(
            String matchmakingId,
            Instant purgedAt
    ) implements MatchmakingEvent {
    }
}
