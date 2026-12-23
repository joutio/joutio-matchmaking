package com.joutio.matchmaking.application.handler.query;

import com.joutio.matchmaking.application.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Lecture des recherches, telles que la projection les tient. */
@Component
public class MatchmakingQueryHandler {

    private final MatchmakingRepositoryPort matchmakings;

    public MatchmakingQueryHandler(MatchmakingRepositoryPort matchmakings) {
        this.matchmakings = matchmakings;
    }

    /** {@code null} tant que la projection n'a pas écrit la recherche, ou après sa purge. */
    @QueryHandler
    public @Nullable Matchmaking handle(MatchmakingQuery.GetMatchmakingQuery query) {
        return matchmakings.findById(query.matchmakingId()).orElse(null);
    }
}
