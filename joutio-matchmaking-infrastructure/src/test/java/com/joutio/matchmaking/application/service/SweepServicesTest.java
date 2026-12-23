package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.application.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.application.saga.RoomFailureRecorder;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les balayeurs rattrapent les deadlines perdues avec leur pod. */
class SweepServicesTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private final CommandGateway commandGateway = Mockito.mock(CommandGateway.class);

    SweepServicesTest() {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void rooms_expireStallOrPurgeByTheirLastFact() {
        RoomRepositoryPort rooms = Mockito.mock(RoomRepositoryPort.class);
        RoomIdentifier open = new RoomIdentifier("open");
        RoomIdentifier stalled = new RoomIdentifier("stalled");
        RoomIdentifier ended = new RoomIdentifier("ended");
        when(rooms.findOpenExpiredBefore(NOW.minus(Deadline.ROOM_SWEEP_GRACE))).thenReturn(List.of(open));
        when(rooms.findPreparingUpdatedBefore(NOW.minus(Deadline.ROOM_PREPARATION_STALL))).thenReturn(List.of(stalled));
        when(rooms.findTerminalUpdatedBefore(NOW.minus(Deadline.ROOM_RETENTION).minus(Deadline.ROOM_SWEEP_GRACE)))
                .thenReturn(List.of(ended));
        RoomSweepService sweep = new RoomSweepService(
                rooms,
                commandGateway,
                new RoomFailureRecorder(new SimpleMeterRegistry()),
                CLOCK);

        sweep.sweep();

        verify(commandGateway).send(new RoomCommand.ExpireRoomCommand(open));
        verify(commandGateway).send(new RoomCommand.FailRoomCommand(stalled, RoomFailureReason.ROOM_PREPARATION_STALLED));
        verify(commandGateway).send(new RoomCommand.PurgeRoomCommand(ended));
    }

    @Test
    void searches_expireOrPurgeByTheirLastFact() {
        MatchmakingRepositoryPort matchmakings = Mockito.mock(MatchmakingRepositoryPort.class);
        MatchmakingIdentifier searching = new MatchmakingIdentifier("searching");
        MatchmakingIdentifier ended = new MatchmakingIdentifier("ended");
        when(matchmakings.findSearchingExpiredBefore(NOW.minus(Deadline.MATCHMAKING_EXPIRY_GRACE)))
                .thenReturn(List.of(searching));
        when(matchmakings.findTerminalUpdatedBefore(
                NOW.minus(Deadline.MATCHMAKING_RETENTION).minus(Deadline.MATCHMAKING_SWEEP_GRACE)))
                .thenReturn(List.of(ended));
        MatchmakingSweepService sweep = new MatchmakingSweepService(matchmakings, commandGateway, CLOCK);

        sweep.sweep();

        verify(commandGateway).send(new MatchmakingCommand.ExpireMatchmakingCommand(searching));
        verify(commandGateway).send(new MatchmakingCommand.PurgeMatchmakingCommand(ended));
    }

    @Test
    void challenges_expireFailOrPurgeByTheirLastFact() {
        ChallengeRepositoryPort challenges = Mockito.mock(ChallengeRepositoryPort.class);
        ChallengeIdentifier pending = new ChallengeIdentifier("pending");
        ChallengeIdentifier stalled = new ChallengeIdentifier("stalled");
        when(challenges.findAcceptedUpdatedBefore(
                NOW.minus(Deadline.CHALLENGE_ROOM_CREATION_TIMEOUT).minus(Deadline.CHALLENGE_SWEEP_GRACE)))
                .thenReturn(List.of(stalled));
        ChallengeIdentifier settled = new ChallengeIdentifier("settled");
        when(challenges.findPendingExpiredBefore(NOW.minus(Deadline.CHALLENGE_SWEEP_GRACE)))
                .thenReturn(List.of(pending));
        when(challenges.findSettledUpdatedBefore(
                NOW.minus(Deadline.CHALLENGE_RETENTION).minus(Deadline.CHALLENGE_SWEEP_GRACE)))
                .thenReturn(List.of(settled));
        ChallengeSweepService sweep = new ChallengeSweepService(challenges, commandGateway, CLOCK);

        sweep.sweep();

        verify(commandGateway).send(new ChallengeCommand.ExpireChallengeCommand(pending));
        verify(commandGateway).send(new ChallengeCommand.FailChallengeCommand(stalled));
        verify(commandGateway).send(new ChallengeCommand.PurgeChallengeCommand(settled));
    }
}
