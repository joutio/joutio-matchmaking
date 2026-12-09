package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Filet des recherches dont la deadline en mémoire a été perdue avec son pod :
 * <ul>
 *   <li>recherche encore {@code SEARCHING} {@link Deadline#MATCHMAKING_EXPIRY_GRACE} après son échéance : expirée ;</li>
 *   <li>recherche terminée non purgée après sa rétention et {@link Deadline#MATCHMAKING_SWEEP_GRACE} : purgée.</li>
 * </ul>
 * Commandes idempotentes. Planifié par {@code SweepTaskConfiguration}.
 */
@Service
@Component
public class MatchmakingSweepService {

    private static final Logger logger = LoggerFactory.getLogger(MatchmakingSweepService.class);

    private final MatchmakingRepositoryPort matchmakings;
    private final CommandGateway commandGateway;
    private final Clock clock;

    public MatchmakingSweepService(MatchmakingRepositoryPort matchmakings, CommandGateway commandGateway, Clock clock) {
        this.matchmakings = matchmakings;
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    public void sweep() {
        Instant now = clock.instant();
        Instant expireBefore = now.minus(Deadline.MATCHMAKING_EXPIRY_GRACE);
        for (MatchmakingIdentifier matchmakingId : matchmakings.findSearchingExpiredBefore(expireBefore)) {
            logger.warn("Recherche restée ouverte après son échéance, expirée: matchmakingId={}", matchmakingId);
            send(new MatchmakingCommand.ExpireMatchmakingCommand(matchmakingId, now), matchmakingId);
        }
        Instant purgeBefore = now.minus(Deadline.MATCHMAKING_RETENTION).minus(Deadline.MATCHMAKING_SWEEP_GRACE);
        for (MatchmakingIdentifier matchmakingId : matchmakings.findTerminalUpdatedBefore(purgeBefore)) {
            send(new MatchmakingCommand.PurgeMatchmakingCommand(matchmakingId, now), matchmakingId);
        }
    }

    private void send(MatchmakingCommand command, MatchmakingIdentifier matchmakingId) {
        commandGateway.send(command).exceptionally(error -> {
            logger.debug("Balayage de recherche ignoré: matchmakingId={} ({})", matchmakingId, error.getMessage());
            return null;
        });
    }
}
