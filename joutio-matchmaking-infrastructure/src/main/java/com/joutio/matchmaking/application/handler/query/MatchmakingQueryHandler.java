package com.joutio.matchmaking.application.handler.query;

import com.joutio.matchmaking.domain.model.Matchmaking;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.query.MatchmakingQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Lecture des tickets d'appariement, tels que la projection les tient. */
@Component
public class MatchmakingQueryHandler {

    private final MatchmakingRepositoryPort tickets;

    public MatchmakingQueryHandler(MatchmakingRepositoryPort tickets) {
        this.tickets = tickets;
    }

    /** {@code null} tant que la projection n'a pas écrit le ticket, ou après sa purge. */
    @QueryHandler
    public @Nullable Matchmaking handle(MatchmakingQuery.GetMatchmakingQuery query) {
        return tickets.findById(query.matchmakingId()).orElse(null);
    }
}
