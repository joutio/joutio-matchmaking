package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;

/** Requêtes des recherches d'appariement. */
public sealed interface MatchmakingQuery {

    /** Une recherche ({@link Matchmaking}), {@code null} avant sa projection, puis sa valeur à chaque changement. */
    record GetMatchmakingQuery(MatchmakingIdentifier matchmakingId) implements MatchmakingQuery {
    }
}
