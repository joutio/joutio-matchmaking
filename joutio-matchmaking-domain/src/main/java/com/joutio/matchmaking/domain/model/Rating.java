package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** L'Elo d'un joueur, fait de progression recopié côté commande ; jamais négatif. */
public record Rating(int value) implements ValueObject {

    /** L'Elo d'un joueur sans duel classé, pour l'appariement. */
    public static final Rating DEFAULT = new Rating(200);

    public Rating {
        if (value < 0) {
            throw new MatchmakingValueProblems.NegativeRatingProblem(value);
        }
    }

    /** L'Elo tel que progression le calcule, ramené à zéro s'il passe en dessous. */
    public static Rating fromElo(int elo) {
        return new Rating(Math.max(0, elo));
    }

    /** L'écart absolu avec un autre Elo. */
    public int distanceTo(Rating other) {
        return Math.abs(value - other.value);
    }
}
