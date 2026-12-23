package com.joutio.matchmaking.infrastructure.in.scheduler;

import com.github.kagkarlsson.scheduler.task.helper.RecurringTask;
import com.github.kagkarlsson.scheduler.task.helper.Tasks;
import com.github.kagkarlsson.scheduler.task.schedule.FixedDelay;
import com.joutio.matchmaking.application.service.ChallengeSweepService;
import com.joutio.matchmaking.application.service.MatchmakingSweepService;
import com.joutio.matchmaking.application.service.RoomSweepService;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Balayeurs planifiés en tâches récurrentes db-scheduler : une seule réplique exécute chaque passage (verrou par ligne
 * de {@code scheduled_tasks}).
 */
@Configuration
@PrimaryAdapter
public class SweepTaskConfiguration {

    private static final Duration SWEEP_INTERVAL = Duration.ofMinutes(1);

    @Bean
    public RecurringTask<Void> challengeSweepTask(ChallengeSweepService challenges) {
        return Tasks.recurring("challenge-sweep", FixedDelay.of(SWEEP_INTERVAL))
                .execute((instance, context) -> challenges.sweep());
    }

    @Bean
    public RecurringTask<Void> roomSweepTask(RoomSweepService rooms) {
        return Tasks.recurring("room-sweep", FixedDelay.of(SWEEP_INTERVAL))
                .execute((instance, context) -> rooms.sweep());
    }

    @Bean
    public RecurringTask<Void> matchmakingSweepTask(MatchmakingSweepService matchmakings) {
        return Tasks.recurring("matchmaking-sweep", FixedDelay.of(SWEEP_INTERVAL))
                .execute((instance, context) -> matchmakings.sweep());
    }
}
