package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'un sujet (theme). Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record TopicIdentifier(String value) implements Identifier {

    public TopicIdentifier {
        IdentifierProblems.requireValue(value, TopicIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
