package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.QuestionDifficulty;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Le tirage des questions d'une partie (theme) : des questions approuvées dans toutes les langues demandées. La
 * difficulté visée et les questions déjà jouées ne règlent que l'ordre. Requête non bloquante.
 */
@SecondaryPort
public interface QuestionDrawPort {

    CompletableFuture<DrawnQuestions> draw(TopicIdentifier topicId,
                                           Set<Language> languages,
                                           QuestionDifficulty target,
                                           PlayedQuestions playedQuestions);
}
