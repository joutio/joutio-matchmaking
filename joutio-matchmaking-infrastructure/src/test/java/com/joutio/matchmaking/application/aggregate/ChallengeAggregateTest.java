package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.FakeDuelFacts;
import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.model.DuelAccount;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RematchSource;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.TestExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

class ChallengeAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(30);
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final PlayerIdentifier CAROL = new PlayerIdentifier("carol");
    private static final GameIdentifier SOURCE_GAME = new GameIdentifier("game-0");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PlayerSnapshot PROFILE =
            new PlayerSnapshot(new PlayerName("Player"), Language.FR, new TopicXp(0), null);

    private final AggregateTestFixture<ChallengeAggregate> fixture =
            new AggregateTestFixture<>(ChallengeAggregate.class);
    private final FakeDuelFacts facts = new FakeDuelFacts();

    @BeforeEach
    void setUp() {
        fixture.registerInjectableResource((DuelFactsPort) facts);
        facts.player(ALICE, PROFILE).player(BOB, PROFILE).player(CAROL, PROFILE);
    }

    // ── Envoi ──

    @Test
    void issue_waitsForTheOpponentForAnHour() {
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectEvents(issued(null))
                .expectScheduledDeadlineWithName(ChallengeRules.EXPIRY, Deadline.CHALLENGE_EXPIRY);
    }

    @Test
    void aRematch_ofAHumanDuel_waitsTenSeconds() {
        facts.games.put(SOURCE_GAME, new RematchSource(SOURCE_GAME, Set.of(ALICE, BOB), false));
        fixture.givenCurrentTime(NOW)
                .when(issue(SOURCE_GAME))
                .expectEvents(issued(SOURCE_GAME))
                .expectScheduledDeadlineWithName(ChallengeRules.REMATCH_EXPIRY, Deadline.CHALLENGE_EXPIRY);
    }

    @Test
    void aRematch_ofAnUnknownGame_isNotFound() {
        fixture.givenCurrentTime(NOW)
                .when(issue(SOURCE_GAME))
                .expectException(ChallengeProblems.RematchSourceNotFoundProblem.class);
    }

    @Test
    void aRematch_byAPlayerOutsideTheSourceGame_isNotAllowed() {
        facts.games.put(SOURCE_GAME, new RematchSource(SOURCE_GAME, Set.of(CAROL, BOB), false));
        fixture.givenCurrentTime(NOW)
                .when(issue(SOURCE_GAME))
                .expectException(ChallengeProblems.RematchNotAllowedProblem.class);
    }

    @Test
    void challengingOneself_isRefused() {
        fixture.givenCurrentTime(NOW)
                .when(new ChallengeCommand.IssueChallengeCommand(CHALLENGE, ALICE, ALICE, TOPIC, null))
                .expectException(ChallengeProblems.SelfChallengeProblem.class);
    }

    @Test
    void anUnknownOpponent_isNotFound() {
        facts.accounts.remove(BOB);
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(DuelProblems.PlayerNotFoundProblem.class);
    }

    @Test
    void aDeletedOpponent_isRefused() {
        facts.accounts.put(BOB, new DuelAccount(BOB, true, false, null));
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(ChallengeProblems.OpponentDeletedProblem.class);
    }

    @Test
    void aSuspendedOpponent_isRefusedUntilTheEndOfTheSuspension() {
        facts.accounts.put(BOB, new DuelAccount(BOB, false, true, NOW.plus(Duration.ofDays(1))));
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(ChallengeProblems.OpponentSuspendedProblem.class);
        fixture.givenCurrentTime(NOW.plus(Duration.ofDays(2)))
                .when(issue(null))
                .expectSuccessfulHandlerExecution();
    }

    @Test
    void anUnpublishedTopic_isRefused() {
        facts.unpublished.add(TOPIC);
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(DuelProblems.TopicUnavailableProblem.class);
    }

    @Test
    void aBlockedOpponent_isUnavailable() {
        facts.block(BOB, ALICE);
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(DuelProblems.PlayerUnavailableProblem.class);
    }

    @Test
    void aPendingChallengeInTheOtherDirection_isAConflict() {
        facts.pending.add(new PendingChallenge(new ChallengeIdentifier("challenge-0"), BOB, ALICE, TOPIC));
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(ChallengeProblems.ChallengeAlreadyPendingProblem.class);
    }

    @Test
    void thePlanQuota_isJudgedOnSentChallenges() {
        for (int index = 0; index < DuelPlan.FREE.pendingChallenges(); index++) {
            facts.pending.add(new PendingChallenge(new ChallengeIdentifier("sent-" + index), ALICE, CAROL,
                    new TopicIdentifier("t-" + index)));
        }
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectException(ChallengeProblems.ChallengeQuotaExceededProblem.class);
        facts.plans.put(ALICE, DuelPlan.PREMIUM);
        fixture.givenCurrentTime(NOW)
                .when(issue(null))
                .expectSuccessfulHandlerExecution();
    }

    // ── Réponse ──

    @Test
    void accept_waitsForItsRoom_withoutPurge() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.AcceptChallengeCommand(CHALLENGE, BOB))
                .expectEvents(new ChallengeEvent.ChallengeAcceptedEvent(CHALLENGE, ALICE, BOB, TOPIC, null, LATER))
                .expectNoScheduledDeadlines();
    }

    @Test
    void accept_twice_isIdempotent() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.AcceptChallengeCommand(CHALLENGE, BOB))
                .expectNoEvents();
        at(LATER, issued(null), accepted(), opened())
                .when(new ChallengeCommand.AcceptChallengeCommand(CHALLENGE, BOB))
                .expectNoEvents();
    }

    @Test
    void theRoom_isOpened_thenThePurgeIsScheduled() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.OpenChallengeRoomCommand(CHALLENGE, ROOM))
                .expectEvents(new ChallengeEvent.ChallengeRoomOpenedEvent(CHALLENGE, ALICE, BOB, TOPIC, ROOM, LATER))
                .expectScheduledDeadlineWithName(Deadline.CHALLENGE_RETENTION, Deadline.CHALLENGE_PURGE);
    }

    @Test
    void anOpenedRoom_isNotOpenedAgain() {
        at(LATER, issued(null), accepted(), opened())
                .when(new ChallengeCommand.OpenChallengeRoomCommand(CHALLENGE, ROOM))
                .expectNoEvents();
    }

    @Test
    void aChallengeWithoutItsRoom_fails_thenThePurgeIsScheduled() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.FailChallengeCommand(CHALLENGE))
                .expectEvents(new ChallengeEvent.ChallengeFailedEvent(CHALLENGE, ALICE, BOB, LATER))
                .expectScheduledDeadlineWithName(Deadline.CHALLENGE_RETENTION, Deadline.CHALLENGE_PURGE);
    }

    @Test
    void openOrFail_onAChallengeThatNoLongerWaits_isANoOp() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.OpenChallengeRoomCommand(CHALLENGE, ROOM))
                .expectNoEvents();
        at(LATER, issued(null), accepted(), opened())
                .when(new ChallengeCommand.FailChallengeCommand(CHALLENGE))
                .expectNoEvents();
    }

    @Test
    void anAcceptedChallenge_isNotPurgedWhileItsRoomIsAwaited() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.PurgeChallengeCommand(CHALLENGE))
                .expectNoEvents();
    }

    @Test
    void accept_byTheChallenger_isNotAllowed() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.AcceptChallengeCommand(CHALLENGE, ALICE))
                .expectException(ChallengeProblems.ChallengeNotAllowedProblem.class);
    }

    @Test
    void decline_afterAcceptance_isRefused() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.DeclineChallengeCommand(CHALLENGE, BOB))
                .expectException(ChallengeProblems.ChallengeNotPendingProblem.class);
    }

    @Test
    void decline_byTheOpponent_endsTheChallenge() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.DeclineChallengeCommand(CHALLENGE, BOB))
                .expectEvents(new ChallengeEvent.ChallengeDeclinedEvent(CHALLENGE, ALICE, BOB, TOPIC, LATER));
    }

    // ── Relance et annulation ──

    @Test
    void reminder_beforeTenMinutes_isRefused() {
        at(NOW.plus(Duration.ofMinutes(9)), issued(null))
                .when(new ChallengeCommand.RemindChallengeCommand(CHALLENGE, ALICE))
                .expectException(ChallengeProblems.ChallengeReminderCooldownProblem.class);
    }

    @Test
    void reminder_afterTenMinutes_resendsTheChallenge() {
        Instant remindedAt = NOW.plus(ChallengeRules.REMINDER_COOLDOWN);
        at(remindedAt, issued(null))
                .when(new ChallengeCommand.RemindChallengeCommand(CHALLENGE, ALICE))
                .expectEvents(new ChallengeEvent.ChallengeRemindedEvent(CHALLENGE, ALICE, BOB, TOPIC, null,
                        NOW.plus(ChallengeRules.EXPIRY), remindedAt, ChallengeRules.nextReminderAt(remindedAt)));
    }

    @Test
    void cancel_byTheChallenger_endsTheChallenge() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.CancelChallengeCommand(CHALLENGE, ALICE,
                        ChallengeCancelReason.PLAYER_CANCELLED))
                .expectEvents(new ChallengeEvent.ChallengeCancelledEvent(CHALLENGE, ALICE, BOB,
                        ChallengeCancelReason.PLAYER_CANCELLED, LATER));
    }

    @Test
    void cancel_onceSettled_isANoOp() {
        at(LATER, issued(null), accepted())
                .when(new ChallengeCommand.CancelChallengeCommand(CHALLENGE, ALICE,
                        ChallengeCancelReason.PLAYER_BLOCKED))
                .expectNoEvents();
    }

    // ── Échéance et purge ──

    @Test
    void anUnansweredChallenge_expiresAtItsDeadline() {
        Instant expiresAt = NOW.plus(ChallengeRules.EXPIRY);
        fixture.givenCurrentTime(NOW)
                .andGivenCommands(issue(null))
                .whenThenTimeElapses(ChallengeRules.EXPIRY)
                .expectEvents(new ChallengeEvent.ChallengeExpiredEvent(CHALLENGE, ALICE, BOB, expiresAt));
    }

    @Test
    void theSweep_expiresOnlyAfterTheDeadline() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.ExpireChallengeCommand(CHALLENGE))
                .expectNoEvents();
        Instant expiresAt = NOW.plus(ChallengeRules.EXPIRY);
        at(expiresAt, issued(null))
                .when(new ChallengeCommand.ExpireChallengeCommand(CHALLENGE))
                .expectEvents(new ChallengeEvent.ChallengeExpiredEvent(CHALLENGE, ALICE, BOB, expiresAt));
    }

    @Test
    void aSettledChallenge_isPurgedAfterItsRetention() {
        Instant purgedAt = LATER.plus(Deadline.CHALLENGE_RETENTION);
        fixture.givenCurrentTime(LATER)
                .andGiven(issued(null))
                .andGivenCommands(new ChallengeCommand.DeclineChallengeCommand(CHALLENGE, BOB))
                .whenThenTimeElapses(Deadline.CHALLENGE_RETENTION)
                .expectEvents(new ChallengeEvent.ChallengePurgedEvent(CHALLENGE, ALICE, BOB, purgedAt))
                .expectMarkedDeleted();
    }

    @Test
    void aPendingChallenge_isNeverPurged() {
        at(LATER, issued(null))
                .when(new ChallengeCommand.PurgeChallengeCommand(CHALLENGE))
                .expectNoEvents();
    }

    private TestExecutor<ChallengeAggregate> at(Instant now, Object... events) {
        return fixture.given(events).andGivenCurrentTime(now);
    }

    private static ChallengeCommand.IssueChallengeCommand issue(GameIdentifier sourceGameId) {
        return new ChallengeCommand.IssueChallengeCommand(CHALLENGE, ALICE, BOB, TOPIC, sourceGameId);
    }

    private static ChallengeEvent.ChallengeIssuedEvent issued(GameIdentifier sourceGameId) {
        return new ChallengeEvent.ChallengeIssuedEvent(CHALLENGE, ALICE, BOB, TOPIC, sourceGameId,
                ChallengeRules.expiryAt(sourceGameId, NOW), NOW);
    }

    private static ChallengeEvent.ChallengeAcceptedEvent accepted() {
        return new ChallengeEvent.ChallengeAcceptedEvent(CHALLENGE, ALICE, BOB, TOPIC, null, NOW);
    }

    private static ChallengeEvent.ChallengeRoomOpenedEvent opened() {
        return new ChallengeEvent.ChallengeRoomOpenedEvent(CHALLENGE, ALICE, BOB, TOPIC, ROOM, NOW);
    }
}
