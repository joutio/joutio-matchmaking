package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.application.saga.RoomFailureRecorder;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Filet des salles dont la deadline en mémoire a été perdue avec son pod :
 * <ul>
 *   <li>invitation ou attente dont l'échéance est passée depuis {@link Deadline#ROOM_SWEEP_GRACE} : expirée ;</li>
 *   <li>préparation sans changement depuis {@link Deadline#ROOM_PREPARATION_STALL} : échec
 *       {@code ROOM_PREPARATION_STALLED} ;</li>
 *   <li>salle terminée non purgée après sa rétention et {@link Deadline#ROOM_SWEEP_GRACE} : purgée.</li>
 * </ul>
 * Commandes idempotentes. Planifié par {@code SweepTaskConfiguration}.
 */
@Service
@Component
public class RoomSweepService {

    private static final Logger logger = LoggerFactory.getLogger(RoomSweepService.class);

    private final RoomRepositoryPort rooms;
    private final CommandGateway commandGateway;
    private final RoomFailureRecorder failureRecorder;
    private final Clock clock;

    public RoomSweepService(RoomRepositoryPort rooms,
                            CommandGateway commandGateway,
                            RoomFailureRecorder failureRecorder,
                            Clock clock) {
        this.rooms = rooms;
        this.commandGateway = commandGateway;
        this.failureRecorder = failureRecorder;
        this.clock = clock;
    }

    public void sweep() {
        Instant now = clock.instant();
        for (RoomIdentifier roomId : rooms.findOpenExpiredBefore(now.minus(Deadline.ROOM_SWEEP_GRACE))) {
            send(new RoomCommand.ExpireRoomCommand(roomId, now), roomId);
        }
        for (RoomIdentifier roomId : rooms.findPreparingUpdatedBefore(now.minus(Deadline.ROOM_PREPARATION_STALL))) {
            failureRecorder.record(roomId, RoomFailureReason.ROOM_PREPARATION_STALLED, "step=sweeper", null);
            send(new RoomCommand.FailRoomCommand(roomId, RoomFailureReason.ROOM_PREPARATION_STALLED, now), roomId);
        }
        Instant purgeBefore = now.minus(Deadline.ROOM_RETENTION).minus(Deadline.ROOM_SWEEP_GRACE);
        for (RoomIdentifier roomId : rooms.findTerminalUpdatedBefore(purgeBefore)) {
            send(new RoomCommand.PurgeRoomCommand(roomId, now), roomId);
        }
    }

    private void send(RoomCommand command, RoomIdentifier roomId) {
        commandGateway.send(command).exceptionally(error -> {
            logger.debug("Balayage de salle ignoré: roomId={} ({})", roomId, error.getMessage());
            return null;
        });
    }
}
