package com.joutio.matchmaking.application.handler.event;

import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/**
 * Suppression d'un compte : ses salles non terminées sont annulées au nom de leur initiateur et ses recherches en cours
 * sont annulées, motif {@code ACCOUNT_DELETED}. Salles et recherches sont éphémères : leur purge habituelle les efface.
 */
@Component
@ProcessingGroup("account-deletion-matchmaking")
public class AccountDeletionHandler {

    private final RoomRepositoryPort rooms;
    private final MatchmakingRepositoryPort matchmakings;
    private final CommandGateway commandGateway;

    public AccountDeletionHandler(RoomRepositoryPort rooms,
                                  MatchmakingRepositoryPort matchmakings,
                                  CommandGateway commandGateway) {
        this.rooms = rooms;
        this.matchmakings = matchmakings;
        this.commandGateway = commandGateway;
    }

    @EventHandler
    public void on(UserAccountDeletedEvent event) {
        PlayerIdentifier playerId = new PlayerIdentifier(event.userId().value());
        for (Room room : rooms.findActiveByPlayer(playerId)) {
            commandGateway.send(new RoomCommand.CancelRoomCommand(
                    room.roomId(),
                    room.initiatorId(),
                    RoomCancelReason.ACCOUNT_DELETED,
                    event.deletedAt()));
        }
        for (Matchmaking matchmaking : matchmakings.findSearchingByPlayer(playerId)) {
            commandGateway.send(new MatchmakingCommand.CancelMatchmakingCommand(
                    matchmaking.matchmakingId(),
                    playerId,
                    MatchmakingCancelReason.ACCOUNT_DELETED,
                    event.deletedAt()));
        }
    }
}
