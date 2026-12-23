package com.joutio.matchmaking.domain.identifier;

import com.joutio.microservice.core.domain.exception.IdentifierProblems;
import org.jmolecules.ddd.types.Identifier;
import org.jspecify.annotations.NonNull;

/** Identifiant d'une salle, référence de partage ({@code /j/{roomId}}). Jamais nul ni vide ; sérialisé comme sa valeur, {@link #toString()} sert au routage d'Axon. */
public record RoomIdentifier(String value) implements Identifier {

    public RoomIdentifier {
        IdentifierProblems.requireValue(value, RoomIdentifier.class);
    }

    @NonNull
    @Override
    public String toString() {
        return value;
    }
}
