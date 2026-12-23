package com.joutio.matchmaking.application.saga;

import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import org.axonframework.test.saga.SagaTestFixture;
import org.junit.jupiter.api.Test;

import java.time.Instant;

class ChallengeRoomSagaTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-challenge-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final GameIdentifier SOURCE_GAME = new GameIdentifier("game-0");

    private final SagaTestFixture<ChallengeRoomSaga> fixture = new SagaTestFixture<>(ChallengeRoomSaga.class);

    @Test
    void anAcceptedChallenge_asksForItsRoom_andWaitsForIt() {
        fixture.givenCurrentTime(NOW)
                .whenPublishingA(accepted())
                .expectActiveSagas(1)
                .expectAssociationWith("roomId", ROOM.value())
                .expectDispatchedCommands(
                        new RoomCommand.CreateChallengeRoomCommand(ROOM, TOPIC, ALICE, BOB, SOURCE_GAME))
                .expectScheduledDeadlineWithName(
                        Deadline.CHALLENGE_ROOM_CREATION_TIMEOUT,
                        Deadline.CHALLENGE_ROOM_CREATION);
    }

    @Test
    void theCreatedRoom_isOpenedByTheChallenge() {
        fixture.givenAggregate(CHALLENGE.value()).published(accepted())
                .whenPublishingA(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.REMATCH, null,
                        SOURCE_GAME, NOW.plus(RoomRules.WAITING_EXPIRY), NOW))
                .expectDispatchedCommands(new ChallengeCommand.OpenChallengeRoomCommand(CHALLENGE, ROOM))
                .expectNoScheduledDeadlines()
                .expectActiveSagas(0);
    }

    @Test
    void withoutItsRoomInTime_theChallengeFails() {
        fixture.givenCurrentTime(NOW)
                .andThenAggregate(CHALLENGE.value()).published(accepted())
                .whenTimeElapses(Deadline.CHALLENGE_ROOM_CREATION_TIMEOUT)
                .expectDispatchedCommands(new ChallengeCommand.FailChallengeCommand(CHALLENGE))
                .expectActiveSagas(0);
    }

    private static ChallengeEvent.ChallengeAcceptedEvent accepted() {
        return new ChallengeEvent.ChallengeAcceptedEvent(CHALLENGE, ALICE, BOB, TOPIC, SOURCE_GAME, NOW);
    }
}
