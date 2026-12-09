package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** Le nom affiché d'un joueur, figé à son entrée en salle (profil préparé par le BFF). */
public record PlayerName(String value) implements ValueObject {

    public PlayerName {
        if (value == null || value.isBlank()) {
            throw new MatchmakingValueProblems.PlayerNameEmptyProblem();
        }
    }
}
