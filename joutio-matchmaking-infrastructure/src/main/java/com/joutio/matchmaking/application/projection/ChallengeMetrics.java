package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.query.Challenge;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Compteur produit des défis ({@code joutio_challenges_total{kind, outcome}}) : envoyés, puis acceptés, refusés,
 * annulés ou expirés sans réponse ; {@code kind} distingue le défi de la revanche.
 */
@Component
public class ChallengeMetrics {

    static final String METRIC = "joutio.challenges";

    private final MeterRegistry meterRegistry;

    public ChallengeMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /** Défi envoyé ({@code SENT}) ou résolu (son statut). */
    public void record(Challenge challenge, String outcome) {
        String kind = "CHALLENGE";
        if (challenge.sourceGameId() != null) {
            kind = "REMATCH";
        }
        Counter.builder(METRIC)
                .description("Défis et revanches, par issue")
                .tag("kind", kind)
                .tag("outcome", outcome)
                .register(meterRegistry)
                .increment();
    }
}
