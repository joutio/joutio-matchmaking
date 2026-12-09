package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;

import org.jmolecules.ddd.types.ValueObject;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

/** Les quatre réponses d'une question dans une langue, une par {@link Choice}. */
public record QuestionAnswers(Map<Choice, String> values) implements ValueObject {

    public QuestionAnswers {
        if (values == null || !values.keySet().containsAll(EnumSet.allOf(Choice.class))) {
            throw new MatchmakingValueProblems.InvalidQuestionSnapshotProblem("A question needs an answer for each choice");
        }
        values = Map.copyOf(new EnumMap<>(values));
    }
}
