package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.microservice.core.domain.model.i18n.Language;
import lombok.Builder;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/**
 * Une recherche d'appariement, servie telle quelle à son joueur ({@code GetMatchmakingQuery}) et poussée entière à chaque changement :
 * la projection y applique les {@link MatchmakingEvent} ({@link #apply}). Sert aussi de pool ({@code SEARCHING}).
 *
 * @param opponentId adversaire trouvé, {@code null} avant
 * @param roomId     salle créée pour le duel, {@code null} avant
 * @param version    séquence du dernier fait appliqué
 */
@QueryModel
@Builder(toBuilder = true)
public record Matchmaking(
        MatchmakingIdentifier matchmakingId,
        PlayerIdentifier playerId,
        TopicIdentifier topicId,
        Rating rating,
        Set<Language> languages,
        @Nullable PlayerIdentifier opponentId,
        @Nullable RoomIdentifier roomId,
        MatchmakingStatus status,
        Instant createdAt,
        Instant deadlineAt,
        Instant updatedAt,
        long version
) {

    public Matchmaking {
        languages = Set.copyOf(languages);
    }

    /** La recherche à son lancement. */
    public static Matchmaking started(MatchmakingEvent.MatchmakingStartedEvent event, long version) {
        return Matchmaking.builder()
                .matchmakingId(event.matchmakingId())
                .playerId(event.playerId())
                .topicId(event.topicId())
                .rating(event.rating())
                .languages(event.languages())
                .status(MatchmakingStatus.SEARCHING)
                .createdAt(event.startedAt())
                .deadlineAt(event.deadlineAt())
                .updatedAt(event.startedAt())
                .version(version)
                .build();
    }

    /** La recherche après {@code event}, de séquence {@code version}. */
    public Matchmaking apply(MatchmakingEvent event, long version) {
        Matchmaking next = switch (event) {
            case MatchmakingEvent.MatchmakingStartedEvent started -> started(started, version);
            case MatchmakingEvent.MatchmakingMatchedEvent matched -> toBuilder()
                    .status(MatchmakingStatus.COMPLETED)
                    .opponentId(matched.opponentId())
                    .roomId(matched.roomId())
                    .updatedAt(matched.matchedAt())
                    .build();
            case MatchmakingEvent.MatchmakingCancelledEvent cancelled ->
                    ended(MatchmakingStatus.CANCELLED, cancelled.cancelledAt());
            case MatchmakingEvent.MatchmakingFailedEvent failed -> ended(MatchmakingStatus.FAILED, failed.failedAt());
            case MatchmakingEvent.MatchmakingExpiredEvent expired ->
                    ended(MatchmakingStatus.EXPIRED, expired.expiredAt());
            case MatchmakingEvent.MatchmakingPurgedEvent _ -> this;
        };
        return next.toBuilder().version(version).build();
    }

    private Matchmaking ended(MatchmakingStatus next, Instant at) {
        return toBuilder().status(next).updatedAt(at).build();
    }
}
