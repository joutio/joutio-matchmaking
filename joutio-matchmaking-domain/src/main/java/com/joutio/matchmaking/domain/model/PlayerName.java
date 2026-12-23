package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** Le nom affiché d'un joueur, son pseudonyme figé à son entrée en salle. */
public record PlayerName(String value) implements ValueObject {

    public PlayerName {
        if (value == null || value.isBlank()) {
            throw new MatchmakingValueProblems.PlayerNameEmptyProblem();
        }
    }
}
