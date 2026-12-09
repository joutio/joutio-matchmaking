package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;

/** Problèmes des recherches d'appariement : leur contexte porte {@code matchmakingId}. */
public interface MatchmakingProblems {

    class PlayerNotInMatchmakingProblem extends BaseProblem {
        public PlayerNotInMatchmakingProblem(MatchmakingIdentifier matchmakingId, PlayerIdentifier playerId) {
            super("urn:joutio:matchmaking:playerNotInMatchmaking", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Joueur absent", "Le joueur " + playerId + " n'a pas cette recherche",
                    Map.of("matchmakingId", matchmakingId.value(), "playerId", playerId.value()));
        }
    }

    class MatchmakingNotFoundProblem extends BaseProblem {
        public MatchmakingNotFoundProblem(MatchmakingIdentifier matchmakingId) {
            super("urn:joutio:matchmaking:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Recherche introuvable", "La recherche " + matchmakingId + " n'existe pas",
                    Map.of("matchmakingId", matchmakingId.value()));
        }
    }

    class MatchmakingNotSearchingProblem extends BaseProblem {
        public MatchmakingNotSearchingProblem(MatchmakingIdentifier matchmakingId, MatchmakingStatus status) {
            super("urn:joutio:matchmaking:notSearching", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Recherche non active", "La recherche " + matchmakingId + " est en statut " + status,
                    Map.of("matchmakingId", matchmakingId.value(), "currentStatus", status.name()));
        }
    }
}
