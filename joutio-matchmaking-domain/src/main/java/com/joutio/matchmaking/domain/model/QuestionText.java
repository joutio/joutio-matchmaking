package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.jmolecules.ddd.types.ValueObject;

/** L'énoncé d'une question dans une langue. */
public record QuestionText(String value) implements ValueObject {

    public QuestionText {
        if (value == null || value.isBlank()) {
            throw new MatchmakingValueProblems.InvalidQuestionSnapshotProblem("A question text must not be blank");
        }
    }
}
