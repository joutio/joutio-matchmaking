package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/**
 * Identifiant d'un défi ou d'une revanche, préparé par l'appelant comme tout identifiant de commande. Jamais nul ni
 * vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon.
 */
public record ChallengeIdentifier(String value) implements Identifier {

    public ChallengeIdentifier {
        IdentifierProblems.requireValue(value, ChallengeIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
