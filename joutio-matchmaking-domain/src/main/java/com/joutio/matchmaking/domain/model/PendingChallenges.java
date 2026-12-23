package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

import java.util.List;

/** Les défis en attente où joue un lanceur, envoyés ou reçus : l'unicité par paire et sujet, et son quota. */
public record PendingChallenges(List<PendingChallenge> values) implements ValueObject {

    public PendingChallenges {
        values = List.copyOf(values);
    }

    /** Pas de second défi en attente entre les deux mêmes joueurs sur le même sujet, dans aucun sens. */
    public void requireNonePending(PlayerIdentifier challengerId, PlayerIdentifier opponentId, TopicIdentifier topicId) {
        if (values.stream().anyMatch(pending -> pending.opposes(challengerId, opponentId, topicId))) {
            throw new ChallengeProblems.ChallengeAlreadyPendingProblem(opponentId, topicId);
        }
    }

    /** Seuls les défis <b>envoyés</b> en attente consomment le quota du plan. */
    public void requireQuota(PlayerIdentifier challengerId, DuelPlan plan) {
        long sent = values.stream().filter(pending -> pending.challengerId().equals(challengerId)).count();
        if (sent >= plan.pendingChallenges()) {
            throw new ChallengeProblems.ChallengeQuotaExceededProblem(
                    plan.pendingChallenges(), DuelPlan.PREMIUM.pendingChallenges());
        }
    }
}
