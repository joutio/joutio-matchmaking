package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une question (theme). Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record QuestionIdentifier(String value) implements Identifier {

    public QuestionIdentifier {
        IdentifierProblems.requireValue(value, QuestionIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
