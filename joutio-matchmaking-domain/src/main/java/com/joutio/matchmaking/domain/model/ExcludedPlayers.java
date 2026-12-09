package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** Les joueurs à ne jamais apparier avec le chercheur : ceux en relation de blocage avec lui (préparés par le BFF). */
public record ExcludedPlayers(Set<PlayerIdentifier> values) implements ValueObject {

    public ExcludedPlayers {
        values = Set.copyOf(values);
    }

    public static ExcludedPlayers none() {
        return new ExcludedPlayers(Set.of());
    }

    public boolean contains(PlayerIdentifier playerId) {
        return values.contains(playerId);
    }
}
