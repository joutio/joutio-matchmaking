package com.joutio.matchmaking.application.handler.event;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.application.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingRules;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.microservice.core.domain.model.i18n.Language;
import com.joutio.player.domain.event.PlayerBlockEvent;
import com.joutio.player.domain.event.PlayerPresenceEvent;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les faits venus de player et d'identity qui mettent fin à une présence, une salle ou une recherche. */
class RoomEventHandlersTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final Room ROOM_OF_ALICE_AND_BOB = Room.created(new RoomEvent.RoomCreatedEvent(ROOM,
            new TopicIdentifier("topic-1"), ALICE, BOB, RoomOrigin.CHALLENGE, null, null,
            RoomRules.expiryAtCreation(NOW), NOW), 0);
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final Challenge CHALLENGE_OF_BOB_TO_ALICE = Challenge.issued(new ChallengeEvent.ChallengeIssuedEvent(
            CHALLENGE, BOB, ALICE, new TopicIdentifier("topic-1"), null, ChallengeRules.expiryAt(null, NOW), NOW), 0);

    private final RoomRepositoryPort rooms = Mockito.mock(RoomRepositoryPort.class);
    private final ChallengeRepositoryPort challenges = Mockito.mock(ChallengeRepositoryPort.class);
    private final MatchmakingRepositoryPort matchmakings = Mockito.mock(MatchmakingRepositoryPort.class);
    private final CommandGateway commandGateway = Mockito.mock(CommandGateway.class);

    @Test
    void anOfflinePlayer_leavesTheRoomsWaitingForHim() {
        when(rooms.findWaitingWherePresent(BOB)).thenReturn(List.of(ROOM_OF_ALICE_AND_BOB));
        OfflinePlayerRoomHandler handler =
                new OfflinePlayerRoomHandler(rooms, commandGateway, Clock.fixed(NOW, ZoneOffset.UTC));

        handler.on(new PlayerPresenceEvent.PlayerWentOfflineEvent(
                new com.joutio.player.domain.identifier.PlayerIdentifier(BOB.value()),
                NOW));

        verify(commandGateway).send(new RoomCommand.LeaveRoomCommand(ROOM, BOB, RoomLeaveReason.OFFLINE));
    }

    @Test
    void anOldOfflineFact_isIgnored() {
        OfflinePlayerRoomHandler handler =
                new OfflinePlayerRoomHandler(rooms, commandGateway, Clock.fixed(NOW, ZoneOffset.UTC));

        handler.on(new PlayerPresenceEvent.PlayerWentOfflineEvent(
                new com.joutio.player.domain.identifier.PlayerIdentifier(BOB.value()),
                NOW.minus(OfflinePlayerRoomHandler.MAX_EVENT_AGE).minusSeconds(1)));

        verify(commandGateway, never()).send(any());
    }

    @Test
    void aBlock_cancelsTheOpenRoomsAndPendingChallenges_inTheNameOfTheirInitiator() {
        when(rooms.findOpenBetween(BOB, ALICE)).thenReturn(List.of(ROOM_OF_ALICE_AND_BOB));
        when(challenges.findPendingBetween(BOB, ALICE)).thenReturn(List.of(CHALLENGE_OF_BOB_TO_ALICE));
        PlayerBlockRoomHandler handler = new PlayerBlockRoomHandler(rooms, challenges, commandGateway);

        handler.on(new PlayerBlockEvent.PlayerBlockedEvent(
                new com.joutio.player.domain.identifier.PlayerIdentifier(BOB.value()),
                new com.joutio.player.domain.identifier.PlayerIdentifier(ALICE.value()),
                NOW));

        verify(commandGateway).send(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.PLAYER_BLOCKED));
        verify(commandGateway).send(new ChallengeCommand.CancelChallengeCommand(CHALLENGE, BOB,
                ChallengeCancelReason.PLAYER_BLOCKED));
    }

    @Test
    void aDeletedAccount_cancelsItsChallengesRoomsAndSearches() {
        MatchmakingIdentifier matchmakingId = new MatchmakingIdentifier("matchmaking-1");
        Matchmaking searching = Matchmaking.started(new MatchmakingEvent.MatchmakingStartedEvent(matchmakingId, BOB,
                new TopicIdentifier("topic-1"), new Rating(1_000), Set.of(Language.FR), TopicLanguageCoverage.empty(),
                ExcludedPlayers.none(), NOW, NOW.plus(MatchmakingRules.SEARCH_WINDOW)), 0);
        when(rooms.findActiveByPlayer(BOB)).thenReturn(List.of(ROOM_OF_ALICE_AND_BOB));
        when(matchmakings.findSearchingByPlayer(BOB)).thenReturn(List.of(searching));
        when(challenges.findPendingByPlayer(BOB)).thenReturn(List.of(CHALLENGE_OF_BOB_TO_ALICE));
        AccountDeletionHandler handler = new AccountDeletionHandler(challenges, rooms, matchmakings, commandGateway);

        handler.on(new UserEvent.UserAccountDeletedEvent(
                new UserIdentifier(BOB.value()),
                new AccountDeletionIdentifier("deletion-1"),
                NOW));

        verify(commandGateway).send(new ChallengeCommand.CancelChallengeCommand(CHALLENGE, BOB,
                ChallengeCancelReason.ACCOUNT_DELETED));
        verify(commandGateway).send(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.ACCOUNT_DELETED));
        verify(commandGateway).send(new MatchmakingCommand.CancelMatchmakingCommand(
                matchmakingId,
                BOB,
                MatchmakingCancelReason.ACCOUNT_DELETED));
    }
}
