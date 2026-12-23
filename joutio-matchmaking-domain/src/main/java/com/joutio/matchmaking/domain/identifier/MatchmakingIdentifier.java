package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une recherche d'appariement. Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record MatchmakingIdentifier(String value) implements Identifier {

    public MatchmakingIdentifier {
        IdentifierProblems.requireValue(value, MatchmakingIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
