package com.joutio.matchmaking.infrastructure.out.query;

import com.joutio.matchmaking.application.port.out.TopicAvailabilityPort;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.microservice.core.infrastructure.axon.QueryResponseTypes;
import com.joutio.theme.domain.model.TopicStatus;
import com.joutio.theme.domain.query.Topic;
import com.joutio.theme.domain.query.TopicQuery;
import org.axonframework.queryhandling.QueryGateway;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/** Le sujet est-il toujours publié ? Demandé à theme ; un sujet supprimé ne l'est plus. */
@Component
@SecondaryAdapter
public class TopicAvailabilityAdapter implements TopicAvailabilityPort {

    private final QueryGateway queryGateway;

    public TopicAvailabilityAdapter(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @Override
    public CompletableFuture<Boolean> published(TopicIdentifier topicId) {
        TopicQuery.GetTopicQuery query =
                new TopicQuery.GetTopicQuery(new com.joutio.theme.domain.identifier.TopicIdentifier(topicId.value()));
        return queryGateway.query(query, QueryResponseTypes.instanceOf(Topic.class))
                .thenApply(TopicAvailabilityAdapter::published);
    }

    private static boolean published(@Nullable Topic topic) {
        return topic != null && topic.status() == TopicStatus.PUBLISHED;
    }
}
