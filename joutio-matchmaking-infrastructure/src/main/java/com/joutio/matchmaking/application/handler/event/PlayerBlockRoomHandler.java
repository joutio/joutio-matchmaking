package com.joutio.matchmaking.application.handler.event;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.event.PlayerBlockEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Un blocage (player) met fin, dans les deux sens, aux défis en attente et aux salles ouvertes entre les deux joueurs
 * (salle d'un défi accepté pas encore lancée, salon partagé déjà rejoint). Chacun est annulé au nom de son lanceur.
 */
@Component
@ProcessingGroup("player-block-rooms")
public class PlayerBlockRoomHandler {

    private static final Logger logger = LoggerFactory.getLogger(PlayerBlockRoomHandler.class);

    private final RoomRepositoryPort rooms;
    private final ChallengeRepositoryPort challenges;
    private final CommandGateway commandGateway;

    public PlayerBlockRoomHandler(RoomRepositoryPort rooms,
                                  ChallengeRepositoryPort challenges,
                                  CommandGateway commandGateway) {
        this.rooms = rooms;
        this.challenges = challenges;
        this.commandGateway = commandGateway;
    }

    @EventHandler
    public void on(PlayerBlockEvent.PlayerBlockedEvent event) {
        PlayerIdentifier blockerId = new PlayerIdentifier(event.blockerId().value());
        PlayerIdentifier blockedId = new PlayerIdentifier(event.blockedId().value());
        for (Room room : rooms.findOpenBetween(blockerId, blockedId)) {
            logger.info("Salle annulée par un blocage: roomId={}", room.roomId());
            commandGateway.send(new RoomCommand.CancelRoomCommand(
                    room.roomId(),
                    room.initiatorId(),
                    RoomCancelReason.PLAYER_BLOCKED));
        }
        for (Challenge challenge : challenges.findPendingBetween(blockerId, blockedId)) {
            logger.info("Défi annulé par un blocage: challengeId={}", challenge.challengeId());
            commandGateway.send(new ChallengeCommand.CancelChallengeCommand(
                    challenge.challengeId(),
                    challenge.challengerId(),
                    ChallengeCancelReason.PLAYER_BLOCKED));
        }
    }
}
