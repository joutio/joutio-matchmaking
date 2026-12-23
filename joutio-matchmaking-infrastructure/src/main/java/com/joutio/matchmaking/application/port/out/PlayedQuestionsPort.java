package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Les questions déjà affichées aux joueurs dans un sujet (game). Requête non bloquante : la saga ramène le résultat par
 * commande, jamais par {@code join()}.
 */
@SecondaryPort
public interface PlayedQuestionsPort {

    CompletableFuture<PlayedQuestions> played(TopicIdentifier topicId, Set<PlayerIdentifier> playerIds);
}
