package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.MatchmakingValueProblems;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatchmakingValuesTest {

    @Test
    void playerName_mustNotBeBlank() {
        assertThrows(MatchmakingValueProblems.PlayerNameEmptyProblem.class, () -> new PlayerName(" "));
    }

    @Test
    void topicXpAndRating_mustNotBeNegative() {
        assertThrows(MatchmakingValueProblems.NegativeTopicXpProblem.class, () -> new TopicXp(-1));
        assertThrows(MatchmakingValueProblems.NegativeRatingProblem.class, () -> new Rating(-1));
        assertEquals(150, new Rating(1_000).distanceTo(new Rating(1_150)));
    }

    @Test
    void questionAnswers_needEveryChoice() {
        assertThrows(MatchmakingValueProblems.InvalidQuestionSnapshotProblem.class,
                () -> new QuestionAnswers(Map.of(Choice.A, "a", Choice.B, "b")));
    }

    @Test
    void drawnQuestions_areEnoughWithOnePerRound() {
        assertFalse(new DrawnQuestions(List.of()).enough());
    }
}
