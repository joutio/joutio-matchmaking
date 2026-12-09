package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** La description de l'image d'une question dans une langue, pour les lecteurs d'écran. */
public record ImageAlt(String value) implements ValueObject {

    public ImageAlt {
        if (value == null || value.isBlank()) {
            throw new MatchmakingValueProblems.InvalidQuestionSnapshotProblem("An image description must not be blank");
        }
    }
}
