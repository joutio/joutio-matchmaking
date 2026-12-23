package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.FakeDuelFacts;
import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import com.joutio.matchmaking.domain.model.MatchmakingRules;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

class MatchmakingAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3);
    private static final MatchmakingIdentifier MATCHMAKING = new MatchmakingIdentifier("matchmaking-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final RoomIdentifier OTHER_ROOM = new RoomIdentifier("room-2");
    private static final Rating RATING = new Rating(1_000);
    private static final ExcludedPlayers EXCLUDED = new ExcludedPlayers(Set.of(BOB));

    private final AggregateTestFixture<MatchmakingAggregate> fixture =
            new AggregateTestFixture<>(MatchmakingAggregate.class);
    private final FakeDuelFacts facts = new FakeDuelFacts();

    @BeforeEach
    void setUp() {
        fixture.registerInjectableResource((DuelFactsPort) facts);
        facts.player(ALICE, new PlayerSnapshot(new PlayerName("Alice"), Language.FR, new TopicXp(0), RATING))
                .block(ALICE, BOB);
    }

    @Test
    void start_carriesTheFactsOfThePlayer_andOpensTheSearchWindow() {
        fixture.givenCurrentTime(NOW)
                .when(new MatchmakingCommand.StartMatchmakingCommand(MATCHMAKING, ALICE, TOPIC))
                .expectEvents(started());
    }

    @Test
    void start_withoutRating_takesTheDefaultOne() {
        facts.player(ALICE, new PlayerSnapshot(new PlayerName("Alice"), Language.FR, new TopicXp(0), null));
        fixture.givenCurrentTime(NOW)
                .when(new MatchmakingCommand.StartMatchmakingCommand(MATCHMAKING, ALICE, TOPIC))
                .expectEvents(new MatchmakingEvent.MatchmakingStartedEvent(MATCHMAKING, ALICE, TOPIC, Rating.DEFAULT,
                        Set.of(Language.FR), TopicLanguageCoverage.empty(), EXCLUDED, NOW,
                        NOW.plus(MatchmakingRules.SEARCH_WINDOW)));
    }

    @Test
    void start_onAnUnpublishedTopic_isRefused() {
        facts.unpublished.add(TOPIC);
        fixture.givenCurrentTime(NOW)
                .when(new MatchmakingCommand.StartMatchmakingCommand(MATCHMAKING, ALICE, TOPIC))
                .expectException(DuelProblems.TopicUnavailableProblem.class);
    }

    @Test
    void match_endsTheSearch_andIsIdempotentForTheSameRoom() {
        fixture.given(started())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(MATCHMAKING, BOB, ROOM))
                .expectEvents(matched());
        fixture.given(started(), matched())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(MATCHMAKING, BOB, ROOM))
                .expectNoEvents();
    }

    @Test
    void match_inAnotherRoom_isRefused() {
        fixture.given(started(), matched())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(MATCHMAKING, BOB, OTHER_ROOM))
                .expectException(MatchmakingProblems.MatchmakingNotSearchingProblem.class);
    }

    @Test
    void cancel_keepsItsReason() {
        fixture.given(started())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.CancelMatchmakingCommand(MATCHMAKING, ALICE,
                        MatchmakingCancelReason.PLAYER_LEFT))
                .expectEvents(new MatchmakingEvent.MatchmakingCancelledEvent(MATCHMAKING,
                        MatchmakingCancelReason.PLAYER_LEFT, LATER));
    }

    @Test
    void cancel_byAnotherPlayer_isRefused() {
        fixture.given(started())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.CancelMatchmakingCommand(MATCHMAKING, BOB,
                        MatchmakingCancelReason.PLAYER_CANCELLED))
                .expectException(MatchmakingProblems.PlayerNotInMatchmakingProblem.class);
    }

    @Test
    void cancel_afterMatch_isIgnored() {
        fixture.given(started(), matched())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.CancelMatchmakingCommand(MATCHMAKING, ALICE,
                        MatchmakingCancelReason.PLAYER_CANCELLED))
                .expectNoEvents();
    }

    @Test
    void fail_andExpire_endTheSearchOnce() {
        fixture.given(started())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.FailMatchmakingCommand(MATCHMAKING, MatchmakingFailureReason.ROOM_FAILED))
                .expectEvents(new MatchmakingEvent.MatchmakingFailedEvent(MATCHMAKING, MatchmakingFailureReason.ROOM_FAILED,
                        LATER));
        fixture.given(started(), new MatchmakingEvent.MatchmakingExpiredEvent(MATCHMAKING, LATER))
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.ExpireMatchmakingCommand(MATCHMAKING))
                .expectNoEvents();
    }

    @Test
    void purge_deletesTheSearch() {
        fixture.given(started(), matched())
                .andGivenCurrentTime(LATER)
                .when(new MatchmakingCommand.PurgeMatchmakingCommand(MATCHMAKING))
                .expectEvents(new MatchmakingEvent.MatchmakingPurgedEvent(MATCHMAKING, LATER))
                .expectMarkedDeleted();
    }

    private static MatchmakingEvent.MatchmakingStartedEvent started() {
        return new MatchmakingEvent.MatchmakingStartedEvent(MATCHMAKING, ALICE, TOPIC, RATING, Set.of(Language.FR),
                TopicLanguageCoverage.empty(), EXCLUDED, NOW, NOW.plus(MatchmakingRules.SEARCH_WINDOW));
    }

    private static MatchmakingEvent.MatchmakingMatchedEvent matched() {
        return new MatchmakingEvent.MatchmakingMatchedEvent(MATCHMAKING, BOB, ROOM, LATER);
    }
}
