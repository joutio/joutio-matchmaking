package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** L'Elo d'un joueur, préparé par le BFF depuis progression. */
public record Rating(int value) implements ValueObject {

    public Rating {
        if (value < 0) {
            throw new MatchmakingValueProblems.NegativeRatingProblem(value);
        }
    }

    /** L'écart absolu avec un autre Elo. */
    public int distanceTo(Rating other) {
        return Math.abs(value - other.value);
    }
}
