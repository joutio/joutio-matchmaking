package com.joutio.matchmaking.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestionLevelRulesTest {

    @Test
    void tiers_followTheAverageTopicXp() {
        assertEquals(QuestionDifficulty.EASY, QuestionLevelRules.targetFor(new TopicXp(299)));
        assertEquals(QuestionDifficulty.MEDIUM, QuestionLevelRules.targetFor(new TopicXp(300)));
        assertEquals(QuestionDifficulty.HARD, QuestionLevelRules.targetFor(new TopicXp(1_000)));
        assertEquals(QuestionDifficulty.EXPERT, QuestionLevelRules.targetFor(new TopicXp(2_500)));
        assertEquals(QuestionDifficulty.HARD, QuestionLevelRules.targetFor(new TopicXp(2_000), new TopicXp(400)));
    }

    @Test
    void ignoresTheBot() {
        assertEquals(QuestionDifficulty.EXPERT, QuestionLevelRules.targetFor(new TopicXp(3_000), null));
    }

    @Test
    void withoutAnyMastery_targetsMedium() {
        assertEquals(QuestionDifficulty.MEDIUM, QuestionLevelRules.targetFor((TopicXp) null));
    }
}
