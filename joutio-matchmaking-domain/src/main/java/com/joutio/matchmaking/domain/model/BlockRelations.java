package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** Les joueurs en relation de blocage avec un joueur, dans un sens ou dans l'autre (faits de player recopiés). */
public record BlockRelations(Set<PlayerIdentifier> values) implements ValueObject {

    public BlockRelations {
        values = Set.copyOf(values);
    }

    /** Refus générique, sans dire qui a bloqué qui. */
    public void requireNotBlockedWith(PlayerIdentifier otherId) {
        if (values.contains(otherId)) {
            throw new DuelProblems.PlayerUnavailableProblem(otherId);
        }
    }

    /** Les joueurs à ne jamais apparier avec lui. */
    public ExcludedPlayers excluded() {
        return new ExcludedPlayers(values);
    }
}
