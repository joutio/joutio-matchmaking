package com.joutio.matchmaking.domain.query;

/**
 * Queries de la recherche d'appariement public.
 */
public interface MatchmakingQuery {

    /**
     * Un ticket ({@link com.joutio.matchmaking.domain.model.Matchmaking}), {@code null} tant que la projection ne l'a
     * pas écrit, puis ses {@code MatchmakingEvent} en {@code EventEnvelope}.
     */
    record GetMatchmakingQuery(String matchmakingId) implements MatchmakingQuery {
    }
}
