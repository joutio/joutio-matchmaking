package com.joutio.matchmaking.application.saga;

import com.joutio.game.domain.command.GameCommand;
import com.joutio.matchmaking.MatchmakingFixtures;
import com.joutio.matchmaking.application.service.GamePreparationService;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.QuestionDifficulty;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.port.out.PlayedQuestionsPort;
import com.joutio.matchmaking.domain.port.out.QuestionDrawPort;
import com.joutio.matchmaking.domain.port.out.TopicAvailabilityPort;
import com.joutio.microservice.core.domain.model.i18n.Language;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.test.saga.SagaTestFixture;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.axonframework.test.matchers.Matchers.exactSequenceOf;
import static org.axonframework.test.matchers.Matchers.andNoMore;
import static org.axonframework.test.matchers.Matchers.messageWithPayload;
import static org.hamcrest.Matchers.instanceOf;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * La préparation d'une salle : chaque requête non bloquante revient par une commande {@code Mark*} ou un échec, sans
 * jamais modifier la saga depuis son callback.
 */
class RoomSagaTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final PlayerIdentifier BOT = new PlayerIdentifier("joutio-bot");
    private static final PlayerSnapshot ALICE_PROFILE = MatchmakingFixtures.player("Alice", Language.FR, 2_000);
    private static final PlayerSnapshot BOB_PROFILE = MatchmakingFixtures.player("Bob", Language.EN, 400);
    private static final PlayedQuestions PLAYED = new PlayedQuestions(Set.of(new QuestionIdentifier("q-old")));

    private final PlayedQuestionsPort playedQuestionsPort = Mockito.mock(PlayedQuestionsPort.class);
    private final QuestionDrawPort questionDrawPort = Mockito.mock(QuestionDrawPort.class);
    private final TopicAvailabilityPort topicAvailabilityPort = Mockito.mock(TopicAvailabilityPort.class);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final SagaTestFixture<RoomSaga> fixture = new SagaTestFixture<>(RoomSaga.class);

    RoomSagaTest() {
        fixture.registerResource(Clock.fixed(NOW, ZoneOffset.UTC));
        fixture.registerResource(playedQuestionsPort);
        fixture.registerResource(questionDrawPort);
        fixture.registerResource(topicAvailabilityPort);
        fixture.registerResource(new GamePreparationService());
        fixture.registerResource(new RoomFailureRecorder(meterRegistry));
        fixture.registerResource(new RoomInvitationRecorder(meterRegistry));
        when(topicAvailabilityPort.published(TOPIC)).thenReturn(new CompletableFuture<>());
    }

    @Test
    void bothPlayersPresent_marksThePlayersLoaded_withoutAnyQuery() {
        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomAllPlayersPresentEvent(ROOM, NOW))
                .expectDispatchedCommands(new RoomCommand.MarkRoomPlayersLoadedCommand(ROOM, NOW));

        verifyNoInteractions(playedQuestionsPort, questionDrawPort, topicAvailabilityPort);
    }

    @Test
    void playersLoaded_bringsBackTheQuestionsPlayedByBothHumans() {
        when(playedQuestionsPort.played(TOPIC, Set.of(ALICE, BOB))).thenReturn(CompletableFuture.completedFuture(PLAYED));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomPlayersLoadedEvent(ROOM, NOW))
                .expectDispatchedCommands(new RoomCommand.MarkRoomPlayedQuestionsLoadedCommand(ROOM, PLAYED, NOW));
    }

    @Test
    void aBotRoom_onlyAsksTheHistoryOfItsHuman() {
        when(playedQuestionsPort.played(TOPIC, Set.of(ALICE))).thenReturn(CompletableFuture.completedFuture(PLAYED));

        fixture.givenAPublished(botRoomCreated())
                .andThenAPublished(new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW))
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .whenPublishingA(new RoomEvent.RoomPlayersLoadedEvent(ROOM, NOW))
                .expectDispatchedCommands(new RoomCommand.MarkRoomPlayedQuestionsLoadedCommand(ROOM, PLAYED, NOW));
    }

    @Test
    void aHistoryTimeout_failsTheRoom_andCountsIt() {
        when(playedQuestionsPort.played(TOPIC, Set.of(ALICE, BOB)))
                .thenReturn(CompletableFuture.failedFuture(new TimeoutException()));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomPlayersLoadedEvent(ROOM, NOW))
                .expectDispatchedCommands(
                        new RoomCommand.FailRoomCommand(ROOM, RoomFailureReason.PLAYED_QUESTIONS_TIMEOUT, NOW));

        assertThat(failures(RoomFailureReason.PLAYED_QUESTIONS_TIMEOUT)).isEqualTo(1);
    }

    @Test
    void theDraw_targetsTheAverageMastery_inBothLanguages() {
        DrawnQuestions drawn = MatchmakingFixtures.questionsForAGame();
        when(questionDrawPort.draw(TOPIC, Set.of(Language.FR, Language.EN), QuestionDifficulty.HARD, PLAYED))
                .thenReturn(CompletableFuture.completedFuture(drawn));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomPlayedQuestionsLoadedEvent(ROOM, PLAYED, NOW))
                .expectDispatchedCommands(new RoomCommand.MarkRoomQuestionsLoadedCommand(ROOM, drawn, NOW));
    }

    @Test
    void tooFewQuestions_failTheRoom_withoutCheckingTheTopic() {
        DrawnQuestions tooFew = new DrawnQuestions(List.of(MatchmakingFixtures.question("q-1")));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, tooFew, NOW))
                .expectDispatchedCommands(new RoomCommand.FailRoomCommand(
                        ROOM,
                        RoomFailureReason.TOPIC_NOT_AVAILABLE_IN_LANGUAGE,
                        NOW));

        verifyNoInteractions(topicAvailabilityPort);
    }

    @Test
    void enoughQuestions_checkThatTheTopicIsStillPublished() {
        when(topicAvailabilityPort.published(TOPIC)).thenReturn(CompletableFuture.completedFuture(true));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, MatchmakingFixtures.questionsForAGame(), NOW))
                .expectDispatchedCommands(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM, NOW));
    }

    @Test
    void anUnpublishedTopic_failsTheRoom() {
        when(topicAvailabilityPort.published(TOPIC)).thenReturn(CompletableFuture.completedFuture(false));

        fixture.givenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .whenPublishingA(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, MatchmakingFixtures.questionsForAGame(), NOW))
                .expectDispatchedCommands(new RoomCommand.FailRoomCommand(ROOM, RoomFailureReason.TOPIC_UNAVAILABLE, NOW));
    }

    @Test
    void anAvailableTopic_createsTheGame_andWaitsForItsAcknowledgement() {
        fixture.givenCurrentTime(NOW)
                .andThenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .andThenAPublished(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, MatchmakingFixtures.questionsForAGame(), NOW))
                .whenPublishingA(new RoomEvent.RoomTopicAvailableEvent(ROOM, NOW))
                .expectDispatchedCommandsMatching(exactSequenceOf(
                        messageWithPayload(instanceOf(GameCommand.CreateGameCommand.class)),
                        andNoMore()))
                .expectScheduledDeadlineWithName(Deadline.ROOM_GAME_CREATION_TIMEOUT, Deadline.ROOM_GAME_CREATION);
    }

    @Test
    void aMissingAcknowledgement_failsTheRoom() {
        fixture.givenCurrentTime(NOW)
                .andThenAPublished(created())
                .andThenAPublished(entered(ALICE, ALICE_PROFILE))
                .andThenAPublished(entered(BOB, BOB_PROFILE))
                .andThenAPublished(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, MatchmakingFixtures.questionsForAGame(), NOW))
                .andThenAPublished(new RoomEvent.RoomTopicAvailableEvent(ROOM, NOW))
                .whenTimeElapses(Deadline.ROOM_GAME_CREATION_TIMEOUT)
                .expectDispatchedCommands(
                        new RoomCommand.FailRoomCommand(ROOM, RoomFailureReason.GAME_CREATION_TIMEOUT, NOW));
    }

    @Test
    void theGameCreated_completesTheRoom() {
        fixture.givenAPublished(created())
                .whenPublishingA(new RoomEvent.RoomGameCreatedEvent(ROOM, new GameIdentifier("game-1"), NOW))
                .expectDispatchedCommands(new RoomCommand.CompleteRoomCommand(
                        ROOM,
                        new GameIdentifier("game-1"),
                        NOW));
    }

    @Test
    void anInvitation_expiresAtItsDueInstant_andIsCounted() {
        Instant expiresAt = NOW.plus(RoomRules.INVITATION_EXPIRY);
        fixture.givenCurrentTime(NOW)
                .andThenAPublished(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE, null,
                        null, RoomStatus.INVITED, expiresAt, NOW))
                .whenTimeAdvancesTo(expiresAt)
                .expectDispatchedCommands(new RoomCommand.ExpireRoomCommand(ROOM, expiresAt));

        assertThat(invitations("SENT")).isEqualTo(1);
    }

    @Test
    void aCancelledInvitation_isCounted_andPurgedAfterItsRetention() {
        fixture.givenAPublished(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE, null,
                        null, RoomStatus.INVITED, NOW.plus(RoomRules.INVITATION_EXPIRY), NOW))
                .whenPublishingA(new RoomEvent.RoomCancelledEvent(ROOM, ALICE, RoomCancelReason.PLAYER_CANCELLED,
                        Set.of(ALICE, BOB), NOW))
                .expectScheduledDeadlineWithName(Deadline.ROOM_RETENTION, Deadline.ROOM_PURGE)
                .expectNoScheduledDeadlineWithName(NOW.plus(RoomRules.INVITATION_EXPIRY), Deadline.ROOM_EXPIRY);

        assertThat(invitations("CANCELLED")).isEqualTo(1);
    }

    private double failures(RoomFailureReason reason) {
        Counter counter = meterRegistry.find(RoomFailureRecorder.METRIC).tag("reason", reason.name()).counter();
        if (counter == null) {
            return 0;
        }
        return counter.count();
    }

    private double invitations(String outcome) {
        Counter counter = meterRegistry.find(RoomInvitationRecorder.METRIC).tag("outcome", outcome).counter();
        if (counter == null) {
            return 0;
        }
        return counter.count();
    }

    private static RoomEvent.RoomCreatedEvent created() {
        return new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.MATCHMAKING, null, null,
                RoomStatus.WAITING_PLAYERS, NOW.plus(RoomRules.WAITING_EXPIRY), NOW);
    }

    private static RoomEvent.RoomCreatedEvent botRoomCreated() {
        return new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.NORMAL, null,
                RoomStatus.WAITING_PLAYERS, NOW.plus(RoomRules.WAITING_EXPIRY), NOW);
    }

    private static RoomEvent.RoomEnteredEvent entered(PlayerIdentifier playerId, PlayerSnapshot profile) {
        return new RoomEvent.RoomEnteredEvent(ROOM, playerId, profile, Set.of(ALICE, BOB), NOW);
    }
}
