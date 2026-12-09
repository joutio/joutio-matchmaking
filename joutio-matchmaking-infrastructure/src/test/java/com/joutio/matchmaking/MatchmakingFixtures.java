package com.joutio.matchmaking;

import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.model.Choice;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.QuestionAnswers;
import com.joutio.matchmaking.domain.model.QuestionContent;
import com.joutio.matchmaking.domain.model.QuestionContents;
import com.joutio.matchmaking.domain.model.QuestionDifficulty;
import com.joutio.matchmaking.domain.model.QuestionSnapshot;
import com.joutio.matchmaking.domain.model.QuestionText;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.model.i18n.Language;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Données de test partagées. */
public final class MatchmakingFixtures {

    private MatchmakingFixtures() {
    }

    public static PlayerSnapshot player(String name, Language language, int topicXp) {
        return new PlayerSnapshot(new PlayerName(name), language, new TopicXp(topicXp), new Rating(1_000));
    }

    public static QuestionSnapshot question(String questionId) {
        QuestionAnswers answers = new QuestionAnswers(Map.of(
                Choice.A, "a",
                Choice.B, "b",
                Choice.C, "c",
                Choice.D, "d"));
        QuestionContent content = new QuestionContent(new QuestionText("Question " + questionId), answers, null);
        return new QuestionSnapshot(
                new QuestionIdentifier(questionId),
                new QuestionContents(Map.of(Language.FR, content)),
                null,
                QuestionDifficulty.MEDIUM,
                Choice.A);
    }

    /** Une question par manche. */
    public static DrawnQuestions questionsForAGame() {
        List<QuestionSnapshot> questions = new ArrayList<>();
        for (int index = 0; index < RoomRules.QUESTIONS_PER_GAME; index++) {
            questions.add(question("q-" + index));
        }
        return new DrawnQuestions(questions);
    }
}
