package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.query.Matchmaking;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Observabilité des recherches d'appariement : attente avant appariement ({@code joutio_matchmaking_wait},
 * {@code outcome=MATCHED}) et issues des recherches ({@code joutio_matchmaking_outcomes_total} par issue).
 */
@Component
public class MatchmakingMetrics {

    static final String WAIT = "joutio.matchmaking.wait";
    static final String OUTCOMES = "joutio.matchmaking.outcomes";

    private final MeterRegistry meterRegistry;

    public MatchmakingMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /** Recherche appariée : l'attente court du lancement du ticket à l'appariement. */
    public void matched(Matchmaking matchmaking) {
        Timer.builder(WAIT)
                .description("Attente d'un ticket d'appariement avant appariement")
                .tag("outcome", "MATCHED")
                .register(meterRegistry)
                .record(Duration.between(matchmaking.createdAt(), matchmaking.updatedAt()));
        outcome("MATCHED");
    }

    /** Recherche terminée sans salle (annulée, expirée, échouée) ou purgée : seul le compteur d'issue est incrémenté. */
    public void outcome(String outcome) {
        Counter.builder(OUTCOMES)
                .description("Issues des recherches d'appariement")
                .tag("outcome", outcome)
                .register(meterRegistry)
                .increment();
    }
}
