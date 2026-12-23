package com.joutio.matchmaking.application.saga;

import com.joutio.matchmaking.application.port.out.MatchmakingPoolPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCandidate;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import com.joutio.matchmaking.domain.model.MatchmakingRules;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.test.saga.SagaTestFixture;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.axonframework.test.matchers.Matchers.andNoMore;
import static org.axonframework.test.matchers.Matchers.exactSequenceOf;
import static org.axonframework.test.matchers.Matchers.messageWithPayload;
import static org.hamcrest.Matchers.instanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchmakingSagaTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final MatchmakingIdentifier MATCHMAKING = new MatchmakingIdentifier("matchmaking-1");
    private static final MatchmakingIdentifier OTHER_MATCHMAKING = new MatchmakingIdentifier("matchmaking-2");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final Rating RATING = new Rating(1_000);
    private static final TopicLanguageCoverage COVERAGE = new TopicLanguageCoverage(List.of(
            new TopicLanguageCoverage.LanguageCoverage(Set.of(Language.FR), RoomRules.QUESTIONS_PER_GAME),
            new TopicLanguageCoverage.LanguageCoverage(Set.of(Language.FR, Language.EN), 3)));
    private static final MatchmakingCandidate BOB_FR =
            new MatchmakingCandidate(OTHER_MATCHMAKING, BOB, Set.of(Language.FR), NOW.minusSeconds(2));

    private final MatchmakingPoolPort pool = Mockito.mock(MatchmakingPoolPort.class);
    private final SagaTestFixture<MatchmakingSaga> fixture = new SagaTestFixture<>(MatchmakingSaga.class);

    MatchmakingSagaTest() {
        fixture.registerResource(Clock.fixed(NOW, ZoneOffset.UTC));
        fixture.registerResource(pool);
    }

    @Test
    void anOlderCompatibleSearch_isClaimed_andGetsARoom() {
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(BOB_FR));
        when(pool.claimPair(MATCHMAKING, OTHER_MATCHMAKING)).thenReturn(true);

        fixture.givenCurrentTime(NOW)
                .whenPublishingA(started(ExcludedPlayers.none()))
                .expectDispatchedCommandsMatching(exactSequenceOf(
                        messageWithPayload(instanceOf(RoomCommand.CreateMatchedRoomCommand.class)),
                        andNoMore()))
                .expectScheduledDeadlineWithName(
                        Deadline.MATCHMAKING_ROOM_CREATION_TIMEOUT,
                        Deadline.MATCHMAKING_ROOM_CREATION);
    }

    @Test
    void aBlockedPlayer_isNeverMatched() {
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(BOB_FR));

        fixture.givenNoPriorActivity()
                .whenPublishingA(started(new ExcludedPlayers(Set.of(BOB))))
                .expectNoDispatchedCommands();

        verify(pool, never()).claimPair(any(), any());
    }

    @Test
    void languagesTheTopicDoesNotCover_areSkipped() {
        MatchmakingCandidate bobEn = new MatchmakingCandidate(OTHER_MATCHMAKING, BOB, Set.of(Language.EN), NOW.minusSeconds(2));
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(bobEn));

        fixture.givenNoPriorActivity()
                .whenPublishingA(started(ExcludedPlayers.none()))
                .expectNoDispatchedCommands();
    }

    @Test
    void aNewerSearch_waitsToBeFound() {
        MatchmakingCandidate newer = new MatchmakingCandidate(OTHER_MATCHMAKING, BOB, Set.of(Language.FR), NOW.plusSeconds(1));
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(newer));

        fixture.givenNoPriorActivity()
                .whenPublishingA(started(ExcludedPlayers.none()))
                .expectNoDispatchedCommands();
    }

    @Test
    void withoutOpponent_theSearchExpiresAtItsDeadline() {
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of());
        Instant deadlineAt = NOW.plus(MatchmakingRules.SEARCH_WINDOW);

        fixture.givenCurrentTime(NOW)
                .andThenAPublished(started(ExcludedPlayers.none()))
                .whenTimeAdvancesTo(deadlineAt)
                .expectDispatchedCommands(new MatchmakingCommand.ExpireMatchmakingCommand(MATCHMAKING));
    }

    @Test
    void aSearchRetriesUntilTheOlderSearchAppearsInThePool() {
        when(pool.candidates(TOPIC, RATING, ALICE, 10))
                .thenReturn(List.of())
                .thenReturn(List.of(BOB_FR));
        when(pool.claimPair(MATCHMAKING, OTHER_MATCHMAKING)).thenReturn(true);

        fixture.givenCurrentTime(NOW)
                .andThenAPublished(started(ExcludedPlayers.none()))
                .whenTimeAdvancesTo(NOW.plus(Deadline.MATCHMAKING_RETRY_INTERVAL))
                .expectDispatchedCommandsMatching(exactSequenceOf(
                        messageWithPayload(instanceOf(RoomCommand.CreateMatchedRoomCommand.class)),
                        andNoMore()));
        verify(pool).claimPair(MATCHMAKING, OTHER_MATCHMAKING);
    }

    @Test
    void aSearchClaimedAsCandidateStopsRetryingInsteadOfFailingOnTheClaim() {
        when(pool.isClaimed(MATCHMAKING)).thenReturn(true);

        fixture.givenCurrentTime(NOW)
                .andThenAPublished(started(ExcludedPlayers.none()))
                .whenTimeAdvancesTo(NOW.plus(Deadline.MATCHMAKING_RETRY_INTERVAL))
                .expectNoDispatchedCommands();
        verify(pool, never()).candidates(any(), any(), any(), org.mockito.ArgumentMatchers.anyInt());
        verify(pool, never()).claimPair(any(), any());
    }

    @Test
    void theRoomCreated_matchesBothSearches() {
        RoomIdentifier roomId = new RoomIdentifier("room-" + MATCHMAKING.value());
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(BOB_FR));
        when(pool.claimPair(MATCHMAKING, OTHER_MATCHMAKING)).thenReturn(true);

        fixture.givenAPublished(started(ExcludedPlayers.none()))
                .whenPublishingA(new RoomEvent.RoomCreatedEvent(roomId, TOPIC, ALICE, BOB, RoomOrigin.MATCHMAKING, null,
                        null, NOW.plus(RoomRules.WAITING_EXPIRY), NOW))
                .expectDispatchedCommands(
                        new MatchmakingCommand.MarkMatchmakingMatchedCommand(MATCHMAKING, BOB, roomId),
                        new MatchmakingCommand.MarkMatchmakingMatchedCommand(OTHER_MATCHMAKING, ALICE, roomId));
    }

    @Test
    void aFailedRoom_failsBothSearches() {
        RoomIdentifier roomId = new RoomIdentifier("room-" + MATCHMAKING.value());
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of(BOB_FR));
        when(pool.claimPair(MATCHMAKING, OTHER_MATCHMAKING)).thenReturn(true);

        fixture.givenAPublished(started(ExcludedPlayers.none()))
                .whenPublishingA(new RoomEvent.RoomFailedEvent(roomId, RoomFailureReason.QUESTION_DRAW_FAILED, NOW))
                .expectDispatchedCommands(
                        new MatchmakingCommand.FailMatchmakingCommand(MATCHMAKING, MatchmakingFailureReason.ROOM_FAILED),
                        new MatchmakingCommand.FailMatchmakingCommand(OTHER_MATCHMAKING, MatchmakingFailureReason.ROOM_FAILED));
    }

    @Test
    void anEndedSearch_isPurgedAfterItsRetention() {
        when(pool.candidates(TOPIC, RATING, ALICE, 10)).thenReturn(List.of());

        fixture.givenAPublished(started(ExcludedPlayers.none()))
                .whenPublishingA(new MatchmakingEvent.MatchmakingExpiredEvent(MATCHMAKING, NOW))
                .expectScheduledDeadlineWithName(Deadline.MATCHMAKING_RETENTION, Deadline.MATCHMAKING_PURGE)
                .expectNoScheduledDeadlineWithName(NOW.plus(MatchmakingRules.SEARCH_WINDOW), Deadline.MATCHMAKING_SEARCH);
    }

    private static MatchmakingEvent.MatchmakingStartedEvent started(ExcludedPlayers excludedPlayers) {
        return new MatchmakingEvent.MatchmakingStartedEvent(MATCHMAKING, ALICE, TOPIC, RATING, Set.of(Language.FR),
                COVERAGE, excludedPlayers, NOW, NOW.plus(MatchmakingRules.SEARCH_WINDOW));
    }
}
