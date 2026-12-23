package com.joutio.matchmaking.application.handler.event;

import com.joutio.identity.domain.event.UserEvent.UserAccountDeletedEvent;
import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.application.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/**
 * Suppression d'un compte : ses défis en attente, envoyés ou reçus, sont annulés au nom de leur lanceur, ses salles non
 * terminées au nom de leur initiateur, et ses recherches en cours, motif {@code ACCOUNT_DELETED}. Défis, salles et
 * recherches sont éphémères : leur purge habituelle les efface.
 */
@Component
@ProcessingGroup("account-deletion-matchmaking")
public class AccountDeletionHandler {

    private final ChallengeRepositoryPort challenges;
    private final RoomRepositoryPort rooms;
    private final MatchmakingRepositoryPort matchmakings;
    private final CommandGateway commandGateway;

    public AccountDeletionHandler(ChallengeRepositoryPort challenges,
                                  RoomRepositoryPort rooms,
                                  MatchmakingRepositoryPort matchmakings,
                                  CommandGateway commandGateway) {
        this.challenges = challenges;
        this.rooms = rooms;
        this.matchmakings = matchmakings;
        this.commandGateway = commandGateway;
    }

    @EventHandler
    public void on(UserAccountDeletedEvent event) {
        PlayerIdentifier playerId = new PlayerIdentifier(event.userId().value());
        for (Challenge challenge : challenges.findPendingByPlayer(playerId)) {
            commandGateway.send(new ChallengeCommand.CancelChallengeCommand(
                    challenge.challengeId(),
                    challenge.challengerId(),
                    ChallengeCancelReason.ACCOUNT_DELETED));
        }
        for (Room room : rooms.findActiveByPlayer(playerId)) {
            commandGateway.send(new RoomCommand.CancelRoomCommand(
                    room.roomId(),
                    room.initiatorId(),
                    RoomCancelReason.ACCOUNT_DELETED));
        }
        for (Matchmaking matchmaking : matchmakings.findSearchingByPlayer(playerId)) {
            commandGateway.send(new MatchmakingCommand.CancelMatchmakingCommand(
                    matchmaking.matchmakingId(),
                    playerId,
                    MatchmakingCancelReason.ACCOUNT_DELETED));
        }
    }
}
