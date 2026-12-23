package com.joutio.matchmaking.infrastructure.out.query;

import com.joutio.game.domain.query.GameQuery;
import com.joutio.matchmaking.application.port.out.PlayedQuestionsPort;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Les questions déjà affichées aux joueurs dans un sujet, demandées à game. */
@Component
@SecondaryAdapter
public class PlayedQuestionsAdapter implements PlayedQuestionsPort {

    private final QueryGateway queryGateway;

    public PlayedQuestionsAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<PlayedQuestions> played(TopicIdentifier topicId, Set<PlayerIdentifier> playerIds) {
        Set<com.joutio.game.domain.identifier.PlayerIdentifier> gamePlayerIds = new HashSet<>();
        for (PlayerIdentifier playerId : playerIds) {
            gamePlayerIds.add(new com.joutio.game.domain.identifier.PlayerIdentifier(playerId.value()));
        }
        GameQuery.GetPlayedQuestionIdsQuery query = new GameQuery.GetPlayedQuestionIdsQuery(
                new com.joutio.game.domain.identifier.TopicIdentifier(topicId.value()),
                gamePlayerIds);
        return queryGateway.query(
                        query,
                        QueryResponseTypes.multipleInstancesOf(com.joutio.game.domain.identifier.QuestionIdentifier.class))
                .thenApply(PlayedQuestionsAdapter::toPlayedQuestions);
    }

    private static PlayedQuestions toPlayedQuestions(
            List<com.joutio.game.domain.identifier.QuestionIdentifier> questionIds) {
        Set<QuestionIdentifier> played = new HashSet<>();
        for (com.joutio.game.domain.identifier.QuestionIdentifier questionId : questionIds) {
            played.add(new QuestionIdentifier(questionId.value()));
        }
        return new PlayedQuestions(played);
    }
}
