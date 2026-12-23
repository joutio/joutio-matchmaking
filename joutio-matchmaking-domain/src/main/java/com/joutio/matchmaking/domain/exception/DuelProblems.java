package com.joutio.matchmaking.domain.exception;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;

/** Refus communs aux défis, salons et recherches : un joueur, un sujet, un blocage. */
public interface DuelProblems {

    /** Un joueur sans compte ou sans profil connu. */
    class PlayerNotFoundProblem extends BaseProblem {
        public PlayerNotFoundProblem(PlayerIdentifier playerId) {
            super("urn:joutio:player:notFound", ProblemCategory.BUSINESS_RESOURCE_MISSING,
                    "Player not found", "No such player",
                    Map.of("playerId", playerId.value()));
        }
    }

    /** Refus générique entre deux joueurs en relation de blocage : il ne dit pas qui a bloqué qui. */
    class PlayerUnavailableProblem extends BaseProblem {
        public PlayerUnavailableProblem(PlayerIdentifier playerId) {
            super("urn:joutio:player:unavailable", ProblemCategory.PERMISSION,
                    "Player unavailable", "This action is not available with this player",
                    Map.of("playerId", playerId.value()));
        }
    }

    /** Seul un sujet publié se joue. */
    class TopicUnavailableProblem extends BaseProblem {
        public TopicUnavailableProblem(TopicIdentifier topicId) {
            super("urn:joutio:topic:unavailable", ProblemCategory.BUSINESS_INVALID_COMMAND,
                    "Topic unavailable", "The topic " + topicId + " cannot be played",
                    Map.of("topicId", topicId.value()));
        }
    }
}
