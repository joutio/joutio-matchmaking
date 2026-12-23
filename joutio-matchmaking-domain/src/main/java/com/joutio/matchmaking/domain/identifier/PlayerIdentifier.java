package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'un joueur (compte identity). Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record PlayerIdentifier(String value) implements Identifier {

    public PlayerIdentifier {
        IdentifierProblems.requireValue(value, PlayerIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
