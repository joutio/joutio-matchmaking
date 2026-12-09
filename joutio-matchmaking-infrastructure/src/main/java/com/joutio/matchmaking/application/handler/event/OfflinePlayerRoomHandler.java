package com.joutio.matchmaking.application.handler.event;

import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.player.domain.event.PlayerPresenceEvent.PlayerWentOfflineEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * Filet de la présence en salle : un joueur passé hors ligne (player) n'est plus présent dans les salles qui
 * l'attendent, même quand l'instance du BFF qui le voyait est tombée sans prévenir. Une préparation engagée n'est pas
 * interrompue : l'agrégat ignore alors la sortie.
 */
@Component
@ProcessingGroup("offline-room-presence")
public class OfflinePlayerRoomHandler {

    private static final Logger logger = LoggerFactory.getLogger(OfflinePlayerRoomHandler.class);

    /** Un rejeu d'historique (nouveau processeur, remise à zéro) ne fait sortir personne. */
    static final Duration MAX_EVENT_AGE = Duration.ofMinutes(1);

    private final RoomRepositoryPort rooms;
    private final CommandGateway commandGateway;
    private final Clock clock;

    public OfflinePlayerRoomHandler(RoomRepositoryPort rooms, CommandGateway commandGateway, Clock clock) {
        this.rooms = rooms;
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    @EventHandler
    public void on(PlayerWentOfflineEvent event) {
        if (event.at().isBefore(clock.instant().minus(MAX_EVENT_AGE))) {
            return;
        }
        PlayerIdentifier playerId = new PlayerIdentifier(event.playerId().value());
        for (Room room : rooms.findWaitingWherePresent(playerId)) {
            logger.info("Joueur hors ligne sorti de la salle: roomId={}, playerId={}", room.roomId(), playerId);
            commandGateway.send(new RoomCommand.LeaveRoomCommand(
                    room.roomId(),
                    playerId,
                    RoomLeaveReason.OFFLINE,
                    event.at()));
        }
    }
}
