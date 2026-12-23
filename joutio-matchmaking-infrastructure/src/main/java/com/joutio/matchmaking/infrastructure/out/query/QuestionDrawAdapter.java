package com.joutio.matchmaking.infrastructure.out.query;

import com.joutio.matchmaking.application.port.out.QuestionDrawPort;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.Choice;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.ImageAlt;
import com.joutio.matchmaking.domain.model.MediaUrl;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.QuestionAnswers;
import com.joutio.matchmaking.domain.model.QuestionContent;
import com.joutio.matchmaking.domain.model.QuestionContents;
import com.joutio.matchmaking.domain.model.QuestionDifficulty;
import com.joutio.matchmaking.domain.model.QuestionSnapshot;
import com.joutio.matchmaking.domain.model.QuestionText;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.model.QuestionChoice;
import com.joutio.theme.domain.query.Question;
import com.joutio.theme.domain.query.QuestionQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Le tirage des questions d'une partie, demandé à theme : des questions approuvées dans toutes les langues demandées,
 * jamais jouées et de la difficulté visée d'abord.
 */
@Component
@SecondaryAdapter
public class QuestionDrawAdapter implements QuestionDrawPort {

    private final QueryGateway queryGateway;

    public QuestionDrawAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<DrawnQuestions> draw(TopicIdentifier topicId,
                                                  Set<Language> languages,
                                                  QuestionDifficulty target,
                                                  PlayedQuestions playedQuestions) {
        Set<com.joutio.theme.domain.identifier.QuestionIdentifier> excluded = new HashSet<>();
        for (QuestionIdentifier questionId : playedQuestions.values()) {
            excluded.add(new com.joutio.theme.domain.identifier.QuestionIdentifier(questionId.value()));
        }
        QuestionQuery.GetRandomApprovedQuestionsQuery query = new QuestionQuery.GetRandomApprovedQuestionsQuery(
                new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value()),
                RoomRules.QUESTIONS_PER_GAME,
                languages,
                Set.of(com.joutio.theme.domain.model.QuestionDifficulty.valueOf(target.name())),
                excluded);
        return queryGateway.query(query, QueryResponseTypes.multipleInstancesOf(Question.class))
                .thenApply(QuestionDrawAdapter::toDrawnQuestions);
    }

    private static DrawnQuestions toDrawnQuestions(List<Question> questions) {
        List<QuestionSnapshot> snapshots = new ArrayList<>();
        for (Question question : questions) {
            snapshots.add(toSnapshot(question));
        }
        return new DrawnQuestions(snapshots);
    }

    private static QuestionSnapshot toSnapshot(Question question) {
        Map<Language, QuestionContent> translations = new EnumMap<>(Language.class);
        question.contents().values().forEach((language, content) -> translations.put(language, toContent(content)));
        MediaUrl imageUrl = null;
        if (question.imageUrl() != null) {
            imageUrl = new MediaUrl(question.imageUrl().value());
        }
        QuestionDifficulty difficulty = null;
        if (question.difficulty() != null) {
            difficulty = QuestionDifficulty.valueOf(question.difficulty().name());
        }
        return new QuestionSnapshot(
                new QuestionIdentifier(question.questionId().value()),
                new QuestionContents(translations),
                imageUrl,
                difficulty,
                toChoice(question.correctAnswer()));
    }

    private static QuestionContent toContent(com.joutio.theme.domain.model.QuestionContent content) {
        Map<Choice, String> answers = new EnumMap<>(Choice.class);
        content.answers().values().forEach((choice, text) -> answers.put(toChoice(choice), text));
        ImageAlt imageAlt = null;
        if (content.imageAlt() != null) {
            imageAlt = new ImageAlt(content.imageAlt().value());
        }
        return new QuestionContent(new QuestionText(content.text().value()), new QuestionAnswers(answers), imageAlt);
    }

    private static Choice toChoice(QuestionChoice choice) {
        return Choice.valueOf(choice.name());
    }
}
