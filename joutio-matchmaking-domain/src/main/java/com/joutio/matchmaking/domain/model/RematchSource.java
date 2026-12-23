package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.Set;

/** La partie d'où part une revanche, telle que le côté commande l'a recopiée de game : ses humains, et un bot assis. */
public record RematchSource(GameIdentifier gameId, Set<PlayerIdentifier> humans, boolean againstBot)
        implements ValueObject {

    public RematchSource {
        humans = Set.copyOf(humans);
    }

    /** Le lanceur y a joué, c'était un duel entre humains, et l'adversaire était l'autre joueur. */
    public void requireRematch(PlayerIdentifier challengerId, PlayerIdentifier opponentId) {
        if (!humans.contains(challengerId)) {
            throw new ChallengeProblems.RematchNotAllowedProblem(gameId, challengerId);
        }
        if (againstBot) {
            throw new ChallengeProblems.InvalidRematchProblem(gameId, "A bot duel cannot be rematched with a challenge");
        }
        if (!humans.contains(opponentId)) {
            throw new ChallengeProblems.InvalidRematchProblem(gameId,
                    "opponentId must be the other player of the source game");
        }
    }
}
