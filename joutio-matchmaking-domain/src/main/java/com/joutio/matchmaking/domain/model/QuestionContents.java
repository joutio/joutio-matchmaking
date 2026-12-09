package com.joutio.matchmaking.domain.model;

import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;

import org.jmolecules.ddd.types.ValueObject;

import java.util.Map;

/** Les contenus d'une question, un par langue, au moins un. */
public record QuestionContents(Map<Language, QuestionContent> values) implements ValueObject {

    public QuestionContents {
        if (values == null || values.isEmpty()) {
            throw new MatchmakingValueProblems.InvalidQuestionSnapshotProblem("A question needs a content in one language");
        }
        values = Map.copyOf(values);
    }
}
