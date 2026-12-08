package com.joutio.matchmaking.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestionLevelRulesTest {

    @Test
    void tiers_followTheAverageTopicXp() {
        assertEquals(DrawnQuestionDifficulty.EASY, QuestionLevelRules.targetForTopicXp(299));
        assertEquals(DrawnQuestionDifficulty.MEDIUM, QuestionLevelRules.targetForTopicXp(300));
        assertEquals(DrawnQuestionDifficulty.HARD, QuestionLevelRules.targetForTopicXp(1_000));
        assertEquals(DrawnQuestionDifficulty.EXPERT, QuestionLevelRules.targetForTopicXp(2_500));
        assertEquals(DrawnQuestionDifficulty.HARD, QuestionLevelRules.targetForTopicXp(2_000, 400));
    }

    @Test
    void ignoresTheBot() {
        assertEquals(DrawnQuestionDifficulty.EXPERT, QuestionLevelRules.targetForTopicXp(3_000, null));
    }
}
