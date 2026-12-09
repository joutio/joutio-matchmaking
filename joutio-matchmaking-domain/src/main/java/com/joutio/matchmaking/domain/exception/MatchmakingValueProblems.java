package com.joutio.matchmaking.domain.exception;

import com.joutio.microservice.core.domain.exception.BaseProblem;
import com.joutio.microservice.core.domain.exception.ProblemCategory;

import java.util.Map;

/** Problèmes de validation des value objects de matchmaking : ils ne portent ni salle ni recherche. */
public interface MatchmakingValueProblems {

    class PlayerNameEmptyProblem extends BaseProblem {
        public PlayerNameEmptyProblem() {
            super("urn:joutio:matchmaking:playerNameEmpty", ProblemCategory.VALIDATION, "Empty player name",
                    "A player name must not be blank", Map.of());
        }
    }

    class NegativeTopicXpProblem extends BaseProblem {
        public NegativeTopicXpProblem(int value) {
            super("urn:joutio:matchmaking:negativeTopicXp", ProblemCategory.VALIDATION, "Negative topic XP",
                    "A topic XP must not be negative (" + value + ")", Map.of("value", value));
        }
    }

    class NegativeRatingProblem extends BaseProblem {
        public NegativeRatingProblem(int value) {
            super("urn:joutio:matchmaking:negativeRating", ProblemCategory.VALIDATION, "Negative rating",
                    "A rating must not be negative (" + value + ")", Map.of("value", value));
        }
    }

    class InvalidQuestionSnapshotProblem extends BaseProblem {
        public InvalidQuestionSnapshotProblem(String detail) {
            super("urn:joutio:matchmaking:invalidQuestionSnapshot", ProblemCategory.VALIDATION,
                    "Invalid question snapshot", detail, Map.of());
        }
    }
}
