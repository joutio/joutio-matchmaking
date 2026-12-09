package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** L'adresse de l'image d'une question. */
public record MediaUrl(String value) implements ValueObject {

    public MediaUrl {
        if (value == null || value.isBlank()) {
            throw new MatchmakingValueProblems.InvalidQuestionSnapshotProblem("An image URL must not be blank");
        }
    }
}
