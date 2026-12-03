package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.microservice.core.domain.model.i18n.Language;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/**
 * Une recherche d'appariement (ticket), servie telle quelle à son joueur ({@code GetMatchmakingQuery}) puis tenue à
 * jour par ses {@link MatchmakingEvent} ({@link #apply}). Sert aussi d'index au pool ({@code status = SEARCHING}).
 *
 * @param opponentId adversaire trouvé, {@code null} tant que la recherche n'a pas abouti
 * @param roomId     salle créée pour le duel, {@code null} avant
 * @param version    séquence du dernier événement appliqué
 */
@Builder(toBuilder = true)
public record Matchmaking(
        String matchmakingId,
        String playerId,
        String topicId,
        int rating,
        Set<Language> languages,
        @Nullable String opponentId,
        @Nullable String roomId,
        boolean vsBot,
        MatchmakingStatus status,
        Instant createdAt,
        Instant deadlineAt,
        Instant updatedAt,
        long version
) {

    /** Le ticket à son ouverture : en recherche. */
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

    /** Le ticket après {@code event}, de séquence {@code version}. */
    public Matchmaking apply(MatchmakingEvent event, long version) {
        Matchmaking next = switch (event) {
            case MatchmakingEvent.MatchmakingStartedEvent started -> started(started, version);
            case MatchmakingEvent.MatchmakingMatchedEvent matched -> toBuilder()
                    .status(MatchmakingStatus.COMPLETED)
                    .opponentId(matched.opponentId())
                    .roomId(matched.roomId())
                    .vsBot(matched.vsBot())
                    .updatedAt(matched.matchedAt())
                    .build();
            case MatchmakingEvent.MatchmakingCancelledEvent cancelled -> ended(MatchmakingStatus.CANCELLED,
                    cancelled.cancelledAt());
            case MatchmakingEvent.MatchmakingFailedEvent failed -> ended(MatchmakingStatus.FAILED, failed.failedAt());
            case MatchmakingEvent.MatchmakingExpiredEvent expired -> ended(MatchmakingStatus.EXPIRED,
                    expired.expiredAt());
            case MatchmakingEvent.MatchmakingPurgedEvent _ -> this;
        };
        return next.toBuilder().version(version).build();
    }

    private Matchmaking ended(MatchmakingStatus next, Instant at) {
        return toBuilder().status(next).updatedAt(at).build();
    }
}
