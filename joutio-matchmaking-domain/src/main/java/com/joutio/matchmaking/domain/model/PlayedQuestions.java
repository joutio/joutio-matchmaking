package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** Les questions déjà affichées aux joueurs de la salle dans ce sujet : le tirage les place en dernier. */
public record PlayedQuestions(Set<QuestionIdentifier> values) implements ValueObject {

    public PlayedQuestions {
        values = Set.copyOf(values);
    }

    public static PlayedQuestions none() {
        return new PlayedQuestions(Set.of());
    }
}
