package com.joutio.matchmaking.domain.aggregate;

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
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

class MatchmakingAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(3);
    private static final MatchmakingIdentifier TICKET = new MatchmakingIdentifier("ticket-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final RoomIdentifier OTHER_ROOM = new RoomIdentifier("room-2");
    private static final Rating RATING = new Rating(1_000);
    private static final ExcludedPlayers EXCLUDED = new ExcludedPlayers(Set.of(BOB));

    private final AggregateTestFixture<MatchmakingAggregate> fixture =
            new AggregateTestFixture<>(MatchmakingAggregate.class);

    @Test
    void start_opensTheSearchWindow() {
        fixture.givenNoPriorActivity()
                .when(new MatchmakingCommand.StartMatchmakingCommand(TICKET, ALICE, TOPIC, RATING, Set.of(Language.FR),
                        TopicLanguageCoverage.empty(), EXCLUDED, NOW))
                .expectEvents(started());
    }

    @Test
    void match_endsTheSearch_andIsIdempotentForTheSameRoom() {
        fixture.given(started())
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(TICKET, BOB, ROOM, LATER))
                .expectEvents(matched());
        fixture.given(started(), matched())
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(TICKET, BOB, ROOM, LATER))
                .expectNoEvents();
    }

    @Test
    void match_inAnotherRoom_isRefused() {
        fixture.given(started(), matched())
                .when(new MatchmakingCommand.MarkMatchmakingMatchedCommand(TICKET, BOB, OTHER_ROOM, LATER))
                .expectException(MatchmakingProblems.MatchmakingNotSearchingProblem.class);
    }

    @Test
    void cancel_keepsItsReason() {
        fixture.given(started())
                .when(new MatchmakingCommand.CancelMatchmakingCommand(TICKET, ALICE,
                        MatchmakingCancelReason.PLAYER_LEFT, LATER))
                .expectEvents(new MatchmakingEvent.MatchmakingCancelledEvent(TICKET,
                        MatchmakingCancelReason.PLAYER_LEFT, LATER));
    }

    @Test
    void cancel_byAnotherPlayer_isRefused() {
        fixture.given(started())
                .when(new MatchmakingCommand.CancelMatchmakingCommand(TICKET, BOB,
                        MatchmakingCancelReason.PLAYER_CANCELLED, LATER))
                .expectException(MatchmakingProblems.PlayerNotInMatchmakingProblem.class);
    }

    @Test
    void cancel_afterMatch_isIgnored() {
        fixture.given(started(), matched())
                .when(new MatchmakingCommand.CancelMatchmakingCommand(TICKET, ALICE,
                        MatchmakingCancelReason.PLAYER_CANCELLED, LATER))
                .expectNoEvents();
    }

    @Test
    void fail_andExpire_endTheSearchOnce() {
        fixture.given(started())
                .when(new MatchmakingCommand.FailMatchmakingCommand(TICKET, MatchmakingFailureReason.ROOM_FAILED, LATER))
                .expectEvents(new MatchmakingEvent.MatchmakingFailedEvent(TICKET, MatchmakingFailureReason.ROOM_FAILED,
                        LATER));
        fixture.given(started(), new MatchmakingEvent.MatchmakingExpiredEvent(TICKET, LATER))
                .when(new MatchmakingCommand.ExpireMatchmakingCommand(TICKET, LATER))
                .expectNoEvents();
    }

    @Test
    void purge_deletesTheSearch() {
        fixture.given(started(), matched())
                .when(new MatchmakingCommand.PurgeMatchmakingCommand(TICKET, LATER))
                .expectEvents(new MatchmakingEvent.MatchmakingPurgedEvent(TICKET, LATER))
                .expectMarkedDeleted();
    }

    private static MatchmakingEvent.MatchmakingStartedEvent started() {
        return new MatchmakingEvent.MatchmakingStartedEvent(TICKET, ALICE, TOPIC, RATING, Set.of(Language.FR),
                TopicLanguageCoverage.empty(), EXCLUDED, NOW, NOW.plus(MatchmakingRules.SEARCH_WINDOW));
    }

    private static MatchmakingEvent.MatchmakingMatchedEvent matched() {
        return new MatchmakingEvent.MatchmakingMatchedEvent(TICKET, BOB, ROOM, LATER);
    }
}
