package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.ChallengeQuery.WatchChallengesQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les défis servis : chaque {@link ChallengeEvent} s'applique au défi ({@link Challenge#apply}), qui est enregistré
 * (supprimé à sa purge), puis le défi entier est poussé au commit aux abonnés de {@link WatchChallengesQuery} de ses
 * deux joueurs. Une purge ne pousse rien : l'état terminal reste affiché.
 */
@Component
@ProcessingGroup("challenge-projection")
public class ChallengeProjection {

    private final ChallengeRepositoryPort challenges;
    private final QueryUpdateEmitter emitter;
    private final ChallengeMetrics metrics;

    public ChallengeProjection(ChallengeRepositoryPort challenges,
                               QueryUpdateEmitter emitter,
                               ChallengeMetrics metrics) {
        this.challenges = challenges;
        this.emitter = emitter;
        this.metrics = metrics;
    }

    @EventHandler
    @Transactional
    public void on(ChallengeEvent.ChallengeIssuedEvent event, @SequenceNumber long sequence) {
        Challenge challenge = Challenge.issued(event, sequence);
        save(challenge);
        metrics.record(challenge, "SENT");
    }

    @EventHandler
    @Transactional
    public void on(ChallengeEvent.ChallengePurgedEvent event) {
        challenges.deleteById(event.challengeId());
    }

    @EventHandler
    @Transactional
    public void on(ChallengeEvent event, @SequenceNumber long sequence) {
        Challenge challenge = challenges.findById(event.challengeId())
                .orElseThrow(() -> new ChallengeProblems.ChallengeNotFoundProblem(event.challengeId()));
        Challenge updated = challenge.apply(event, sequence);
        save(updated);
        if (updated.status().isTerminal() && !challenge.status().isTerminal()) {
            metrics.record(updated, updated.status().name());
        }
    }

    private void save(Challenge challenge) {
        challenges.save(challenge);
        emitter.emit(WatchChallengesQuery.class, query -> challenge.involves(query.playerId()), challenge);
    }
}
