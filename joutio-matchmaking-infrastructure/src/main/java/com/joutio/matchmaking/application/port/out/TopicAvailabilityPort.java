package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le sujet est-il toujours publié (theme) ? Vérifié juste avant de créer la partie. Requête non bloquante. */
@SecondaryPort
public interface TopicAvailabilityPort {

    CompletableFuture<Boolean> published(TopicIdentifier topicId);
}
