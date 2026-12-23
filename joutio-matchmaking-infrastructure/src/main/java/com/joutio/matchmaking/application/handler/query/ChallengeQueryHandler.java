package com.joutio.matchmaking.application.handler.query;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.ChallengeQuery;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.axonframework.queryhandling.QueryHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Lectures des défis, tels que la projection les tient. */
@Component
public class ChallengeQueryHandler {

    private final ChallengeRepositoryPort challenges;

    public ChallengeQueryHandler(ChallengeRepositoryPort challenges) {
        this.challenges = challenges;
    }

    @QueryHandler
    public SearchResponse<Challenge> handle(ChallengeQuery.SearchChallengesQuery query) {
        return challenges.search(query.request());
    }

    /** Veille : aucune valeur initiale, seuls les changements suivants sont poussés. */
    @QueryHandler
    public @Nullable Challenge handle(ChallengeQuery.WatchChallengesQuery query) {
        return null;
    }
}
