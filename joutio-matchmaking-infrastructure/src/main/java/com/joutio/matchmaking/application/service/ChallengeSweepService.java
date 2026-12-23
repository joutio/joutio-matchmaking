package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Filet des défis dont la deadline en mémoire a été perdue avec son pod :
 * <ul>
 *   <li>défi en attente dont l'échéance est passée depuis {@link Deadline#CHALLENGE_SWEEP_GRACE} : expiré ;</li>
 *   <li>défi accepté dont le salon n'est pas venu après {@link Deadline#CHALLENGE_ROOM_CREATION_TIMEOUT} et
 *   {@link Deadline#CHALLENGE_SWEEP_GRACE} (saga perdue) : en échec ;</li>
 *   <li>défi résolu non purgé après sa rétention et {@link Deadline#CHALLENGE_SWEEP_GRACE} : purgé.</li>
 * </ul>
 * Commandes idempotentes. Planifié par {@code SweepTaskConfiguration}.
 */
@Service
@Component
public class ChallengeSweepService {

    private static final Logger logger = LoggerFactory.getLogger(ChallengeSweepService.class);

    private final ChallengeRepositoryPort challenges;
    private final CommandGateway commandGateway;
    private final Clock clock;

    public ChallengeSweepService(ChallengeRepositoryPort challenges, CommandGateway commandGateway, Clock clock) {
        this.challenges = challenges;
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    public void sweep() {
        Instant now = clock.instant();
        for (ChallengeIdentifier challengeId : challenges.findPendingExpiredBefore(
                now.minus(Deadline.CHALLENGE_SWEEP_GRACE))) {
            send(new ChallengeCommand.ExpireChallengeCommand(challengeId));
        }
        Instant stalledBefore = now.minus(Deadline.CHALLENGE_ROOM_CREATION_TIMEOUT).minus(Deadline.CHALLENGE_SWEEP_GRACE);
        for (ChallengeIdentifier challengeId : challenges.findAcceptedUpdatedBefore(stalledBefore)) {
            send(new ChallengeCommand.FailChallengeCommand(challengeId));
        }
        Instant purgeBefore = now.minus(Deadline.CHALLENGE_RETENTION).minus(Deadline.CHALLENGE_SWEEP_GRACE);
        for (ChallengeIdentifier challengeId : challenges.findSettledUpdatedBefore(purgeBefore)) {
            send(new ChallengeCommand.PurgeChallengeCommand(challengeId));
        }
    }

    private void send(ChallengeCommand command) {
        commandGateway.send(command).exceptionally(error -> {
            logger.debug("Balayage de défi ignoré: challengeId={} ({})", command.challengeId(), error.getMessage());
            return null;
        });
    }
}
