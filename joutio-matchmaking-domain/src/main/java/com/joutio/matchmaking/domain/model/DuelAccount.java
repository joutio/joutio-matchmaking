package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Le compte d'un joueur tel que le côté commande l'a recopié d'identity : supprimé, ou suspendu jusqu'à
 * {@code suspendedUntil} (sans échéance : jusqu'à la réintégration).
 */
public record DuelAccount(PlayerIdentifier playerId,
                          boolean deleted,
                          boolean suspended,
                          @Nullable Instant suspendedUntil) implements ValueObject {

    public static DuelAccount active(PlayerIdentifier playerId) {
        return new DuelAccount(playerId, false, false, null);
    }

    /** Suspendu à {@code at} : une suspension échue ne compte plus. */
    public boolean suspendedAt(Instant at) {
        return suspended && (suspendedUntil == null || suspendedUntil.isAfter(at));
    }

    /** Un adversaire se défie s'il n'a ni supprimé son compte, ni été suspendu. */
    public void requireChallengeable(Instant at) {
        if (deleted) {
            throw new ChallengeProblems.OpponentDeletedProblem(playerId);
        }
        if (suspendedAt(at)) {
            throw new ChallengeProblems.OpponentSuspendedProblem(playerId);
        }
    }
}
