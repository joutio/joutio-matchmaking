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
    /** Paliers de l'histogramme d'attente : p95 et alerte à 30 s sans la centaine de séries d'un histogramme complet. */
    private static final Duration[] WAIT_BUCKETS = {
            Duration.ofSeconds(1),
            Duration.ofSeconds(2),
            Duration.ofSeconds(5),
            Duration.ofSeconds(10),
            Duration.ofSeconds(15),
            Duration.ofSeconds(30),
            Duration.ofSeconds(60)
    };

    private final MeterRegistry meterRegistry;

    public MatchmakingMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /** Recherche appariée : l'attente court du lancement de la recherche à l'appariement. */
    public void matched(Matchmaking matchmaking) {
        Timer.builder(WAIT)
                .description("Attente d'une recherche d'adversaire avant appariement")
                .tag("outcome", "MATCHED")
                .serviceLevelObjectives(WAIT_BUCKETS)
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
