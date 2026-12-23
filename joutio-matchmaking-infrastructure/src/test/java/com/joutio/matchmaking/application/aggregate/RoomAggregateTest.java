package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.FakeDuelFacts;
import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.axonframework.test.aggregate.TestExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

class RoomAggregateTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(5);
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final PlayerIdentifier CAROL = new PlayerIdentifier("carol");
    private static final PlayerIdentifier BOT = new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID);
    private static final GameIdentifier GAME = new GameIdentifier("game-1");
    private static final GameIdentifier SOURCE_GAME = new GameIdentifier("game-0");
    private static final PlayerSnapshot PROFILE =
            new PlayerSnapshot(new PlayerName("Alice"), Language.FR, new TopicXp(0), null);
    private static final DrawnQuestions NO_QUESTIONS = new DrawnQuestions(List.of());

    private final AggregateTestFixture<RoomAggregate> fixture = new AggregateTestFixture<>(RoomAggregate.class);
    private final FakeDuelFacts facts = new FakeDuelFacts();

    /** Les participants sont des entités, égales par identité : la comparaison d'état d'Axon ne s'y applique pas. */
    @BeforeEach
    void setUp() {
        fixture.setReportIllegalStateChange(false);
        fixture.registerInjectableResource((DuelFactsPort) facts);
        facts.player(ALICE, PROFILE).player(BOB, PROFILE).player(CAROL, PROFILE);
    }

    // ── Création ──

    @Test
    void createShared_waitsForThePlayers() {
        at(NOW)
                .when(new RoomCommand.CreateSharedRoomCommand(ROOM, TOPIC, ALICE))
                .expectEvents(created(RoomOrigin.SHARED, null));
    }

    @Test
    void createShared_onAnUnpublishedTopic_isRefused() {
        facts.unpublished.add(TOPIC);
        at(NOW)
                .when(new RoomCommand.CreateSharedRoomCommand(ROOM, TOPIC, ALICE))
                .expectException(DuelProblems.TopicUnavailableProblem.class);
    }

    @Test
    void createShared_whenOneIsAlreadyOpenOnTheTopic_isAConflict() {
        facts.openRooms.put(ALICE, List.of(new OpenRoom(new RoomIdentifier("room-0"), TOPIC, RoomOrigin.SHARED)));
        at(NOW)
                .when(new RoomCommand.CreateSharedRoomCommand(ROOM, TOPIC, ALICE))
                .expectException(RoomProblems.RoomAlreadyOpenOnTopicProblem.class);
    }

    @Test
    void createShared_beyondThePlanQuota_isRefused() {
        List<OpenRoom> open = new ArrayList<>();
        for (int index = 0; index < DuelPlan.FREE.sharedRooms(); index++) {
            open.add(new OpenRoom(new RoomIdentifier("room-" + index), new TopicIdentifier("t-" + index),
                    RoomOrigin.SHARED));
        }
        facts.openRooms.put(ALICE, open);
        at(NOW)
                .when(new RoomCommand.CreateSharedRoomCommand(ROOM, TOPIC, ALICE))
                .expectException(RoomProblems.RoomQuotaExceededProblem.class);
    }

    @Test
    void createBot_entersTheBotAtOnce_withItsDifficulty() {
        at(NOW)
                .when(new RoomCommand.CreateBotRoomCommand(ROOM, TOPIC, ALICE, BotDifficulty.HARD))
                .expectEvents(
                        new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.HARD,
                                null, NOW.plus(RoomRules.WAITING_EXPIRY), NOW),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW));
    }

    @Test
    void createBot_withoutDifficulty_playsNormal() {
        at(NOW)
                .when(new RoomCommand.CreateBotRoomCommand(ROOM, TOPIC, ALICE, null))
                .expectEvents(
                        new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.NORMAL,
                                null, NOW.plus(RoomRules.WAITING_EXPIRY), NOW),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW));
    }

    @Test
    void createBot_ignoresSharedRooms_butKeepsItsOwnQuota() {
        List<OpenRoom> open = new ArrayList<>();
        for (int index = 0; index < DuelPlan.FREE.botRooms(); index++) {
            open.add(new OpenRoom(new RoomIdentifier("room-" + index), TOPIC, RoomOrigin.BOT));
        }
        facts.openRooms.put(ALICE, open);
        at(NOW)
                .when(new RoomCommand.CreateBotRoomCommand(ROOM, TOPIC, ALICE, null))
                .expectException(RoomProblems.RoomQuotaExceededProblem.class);
    }

    @Test
    void createChallengeRoom_namesTheOpponent_andARematchCarriesItsSourceGame() {
        at(NOW)
                .when(new RoomCommand.CreateChallengeRoomCommand(ROOM, TOPIC, ALICE, BOB, null))
                .expectEvents(created(RoomOrigin.CHALLENGE, BOB));
        at(NOW)
                .when(new RoomCommand.CreateChallengeRoomCommand(ROOM, TOPIC, ALICE, BOB, SOURCE_GAME))
                .expectEvents(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.REMATCH, null,
                        SOURCE_GAME, NOW.plus(RoomRules.WAITING_EXPIRY), NOW));
    }

    @Test
    void createMatchedRoom_waitsForBothPlayers() {
        at(NOW)
                .when(new RoomCommand.CreateMatchedRoomCommand(ROOM, TOPIC, ALICE, BOB))
                .expectEvents(created(RoomOrigin.MATCHMAKING, BOB));
    }

    // ── Présence ──

    @Test
    void initiatorEntry_marksItsPresenceOnly() {
        at(LATER, created(RoomOrigin.CHALLENGE, BOB))
                .when(enter(ALICE))
                .expectEvents(entered(ALICE, ALICE, BOB));
    }

    @Test
    void secondEntry_startsThePreparation() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB))
                .when(enter(BOB))
                .expectEvents(entered(BOB, ALICE, BOB), new RoomEvent.RoomAllPlayersPresentEvent(ROOM, LATER));
    }

    @Test
    void entryTwice_isIdempotent() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB))
                .when(enter(ALICE))
                .expectNoEvents();
    }

    @Test
    void entry_onAnUnpublishedTopic_isRefused() {
        facts.unpublished.add(TOPIC);
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(enter(ALICE))
                .expectException(DuelProblems.TopicUnavailableProblem.class);
    }

    @Test
    void entry_withoutProfile_isRefused() {
        facts.snapshots.remove(ALICE);
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(enter(ALICE))
                .expectException(DuelProblems.PlayerNotFoundProblem.class);
    }

    @Test
    void namedRoom_refusesAnOutsider() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(enter(CAROL))
                .expectException(RoomProblems.RoomNotInvitedProblem.class);
    }

    @Test
    void sharedRoom_letsTheFirstGuestIn_andRefusesAThird() {
        at(LATER, created(RoomOrigin.SHARED, null))
                .when(enter(BOB))
                .expectEvents(entered(BOB, ALICE, BOB));
        at(LATER, created(RoomOrigin.SHARED, null), entered(BOB, ALICE, BOB))
                .when(enter(CAROL))
                .expectException(RoomProblems.RoomAlreadyFullProblem.class);
    }

    @Test
    void sharedRoom_refusesAGuestBlockedWithItsInitiator() {
        facts.block(ALICE, BOB);
        at(LATER, created(RoomOrigin.SHARED, null))
                .when(enter(BOB))
                .expectException(DuelProblems.PlayerUnavailableProblem.class);
    }

    @Test
    void botRoom_humanEntryStartsThePreparation() {
        at(LATER, created(RoomOrigin.BOT, BOT), new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW))
                .when(enter(ALICE))
                .expectEvents(
                        new RoomEvent.RoomEnteredEvent(ROOM, ALICE, PROFILE, Set.of(ALICE), LATER),
                        new RoomEvent.RoomAllPlayersPresentEvent(ROOM, LATER));
    }

    @Test
    void leave_clearsPresenceBeforePreparation() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.LEFT))
                .expectEvents(new RoomEvent.RoomLeftEvent(ROOM, ALICE, RoomLeaveReason.LEFT, Set.of(ALICE, BOB),
                        LATER));
    }

    @Test
    void reentry_afterLeave_isAllowedBeforePreparation() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB), left(ALICE))
                .when(enter(ALICE))
                .expectEvents(entered(ALICE, ALICE, BOB));
    }

    @Test
    void leave_whenAlreadyAbsent_isANoOp() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.OFFLINE))
                .expectNoEvents();
    }

    @Test
    void leave_oncePreparationStarted_isIgnored() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.OFFLINE))
                .expectNoEvents();
    }

    @Test
    void leave_byAnOutsider_isRefused() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, CAROL, RoomLeaveReason.LEFT))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    // ── Appel de l'absent ──

    @Test
    void presenceReminder_callsTheAbsentInvitee() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectEvents(reminded(ALICE, BOB, LATER));
    }

    @Test
    void presenceReminder_isSymmetric() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB), entered(BOB, ALICE, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, BOB))
                .expectEvents(reminded(BOB, ALICE, LATER));
    }

    @Test
    void presenceReminder_byAnAbsentPlayer_isRefused() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectException(RoomProblems.RoomReminderNotAllowedProblem.class);
    }

    @Test
    void presenceReminder_inASharedRoomWithoutGuest_isUnavailable() {
        at(LATER, created(RoomOrigin.SHARED, null), entered(ALICE, ALICE))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectException(RoomProblems.RoomReminderUnavailableProblem.class);
    }

    @Test
    void presenceReminder_byAnOutsider_isRefused() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, CAROL))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    @Test
    void presenceReminder_keepsItsCadence() {
        at(LATER.plusSeconds(9), created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB),
                reminded(ALICE, BOB, LATER))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectException(RoomProblems.RoomReminderCooldownProblem.class);
        Instant again = LATER.plus(RoomRules.PRESENCE_REMINDER_COOLDOWN);
        at(again, created(RoomOrigin.MATCHMAKING, BOB), entered(ALICE, ALICE, BOB), reminded(ALICE, BOB, LATER))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectEvents(reminded(ALICE, BOB, again));
    }

    @Test
    void presenceReminder_inABotRoom_isUnavailable() {
        at(LATER, created(RoomOrigin.BOT, BOT),
                new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW),
                new RoomEvent.RoomEnteredEvent(ROOM, ALICE, PROFILE, Set.of(ALICE), NOW))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectException(RoomProblems.RoomReminderUnavailableProblem.class);
    }

    @Test
    void reminder_oncePreparationStarted_isIgnored() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE))
                .expectNoEvents();
    }

    // ── Préparation ──

    @Test
    void preparation_advancesStepByStep() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.MarkRoomPlayersLoadedCommand(ROOM))
                .expectEvents(new RoomEvent.RoomPlayersLoadedEvent(ROOM, LATER));
        at(LATER, preparing(playersLoaded()).toArray())
                .when(new RoomCommand.MarkRoomPlayedQuestionsLoadedCommand(ROOM, PlayedQuestions.none()))
                .expectEvents(new RoomEvent.RoomPlayedQuestionsLoadedEvent(ROOM, PlayedQuestions.none(), LATER));
        at(LATER, preparing(playersLoaded(), playedQuestionsLoaded()).toArray())
                .when(new RoomCommand.MarkRoomQuestionsLoadedCommand(ROOM, NO_QUESTIONS))
                .expectEvents(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, NO_QUESTIONS, LATER));
        at(LATER, preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded()).toArray())
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM))
                .expectEvents(new RoomEvent.RoomTopicAvailableEvent(ROOM, LATER));
        at(LATER, preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), topicAvailable()).toArray())
                .when(new RoomCommand.MarkRoomGameCreatedCommand(ROOM, GAME))
                .expectEvents(new RoomEvent.RoomGameCreatedEvent(ROOM, GAME, LATER));
    }

    @Test
    void preparationSteps_outOfOrder_areIgnored() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.MarkRoomPlayersLoadedCommand(ROOM))
                .expectNoEvents();
        at(LATER, preparing().toArray())
                .when(new RoomCommand.MarkRoomQuestionsLoadedCommand(ROOM, NO_QUESTIONS))
                .expectNoEvents();
        at(LATER, preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), topicAvailable()).toArray())
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM))
                .expectNoEvents();
    }

    @Test
    void topicAvailable_afterCancellation_isIgnored() {
        at(LATER, preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), cancelled()).toArray())
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM))
                .expectNoEvents();
    }

    @Test
    void complete_endsTheRoom_withOriginAndInitiator() {
        at(LATER, gameCreated().toArray())
                .when(new RoomCommand.CompleteRoomCommand(ROOM, GAME))
                .expectEvents(new RoomEvent.RoomCompletedEvent(ROOM, GAME, RoomOrigin.MATCHMAKING, ALICE,
                        Set.of(ALICE, BOB), LATER));
    }

    @Test
    void complete_beforeTheGameIsCreated_isIgnored() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.CompleteRoomCommand(ROOM, GAME))
                .expectNoEvents();
    }

    // ── Fin ──

    @Test
    void cancel_byInitiator_endsTheRoom_evenDuringPreparation() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.PLAYER_CANCELLED))
                .expectEvents(cancelled());
    }

    @Test
    void cancel_byTheInvitee_isRefused() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.CancelRoomCommand(ROOM, BOB, RoomCancelReason.PLAYER_CANCELLED))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    @Test
    void cancel_ofAnEndedRoom_isANoOp() {
        at(LATER, preparing(cancelled()).toArray())
                .when(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.PLAYER_BLOCKED))
                .expectNoEvents();
    }

    @Test
    void fail_keepsItsReason() {
        at(LATER, preparing().toArray())
                .when(new RoomCommand.FailRoomCommand(ROOM, RoomFailureReason.QUESTION_DRAW_TIMEOUT))
                .expectEvents(new RoomEvent.RoomFailedEvent(ROOM, RoomFailureReason.QUESTION_DRAW_TIMEOUT, LATER));
    }

    @Test
    void expiry_endsAWaitingRoom() {
        Instant expiredAt = NOW.plus(RoomRules.WAITING_EXPIRY);
        at(expiredAt, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.ExpireRoomCommand(ROOM))
                .expectEvents(new RoomEvent.RoomExpiredEvent(ROOM, Set.of(ALICE, BOB), expiredAt));
    }

    @Test
    void expiry_beforeTheDeadline_isIgnored() {
        at(LATER, created(RoomOrigin.MATCHMAKING, BOB))
                .when(new RoomCommand.ExpireRoomCommand(ROOM))
                .expectNoEvents();
    }

    @Test
    void purge_deletesTheRoom() {
        at(LATER, preparing(cancelled()).toArray())
                .when(new RoomCommand.PurgeRoomCommand(ROOM))
                .expectEvents(new RoomEvent.RoomPurgedEvent(ROOM, LATER))
                .expectMarkedDeleted();
    }

    // ── Faits de départ ──

    /** L'horloge d'Axon figée à {@code now}, après {@code events}. */
    private TestExecutor<RoomAggregate> at(Instant now, Object... events) {
        return fixture.given(events).andGivenCurrentTime(now);
    }

    private static RoomCommand.EnterRoomCommand enter(PlayerIdentifier playerId) {
        return new RoomCommand.EnterRoomCommand(ROOM, playerId);
    }

    private static RoomEvent.RoomCreatedEvent created(RoomOrigin origin, PlayerIdentifier inviteeId) {
        BotDifficulty botDifficulty = null;
        if (origin == RoomOrigin.BOT) {
            botDifficulty = BotDifficulty.NORMAL;
        }
        return new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, inviteeId, origin, botDifficulty, null,
                RoomRules.expiryAtCreation(NOW), NOW);
    }

    private static RoomEvent.RoomEnteredEvent entered(PlayerIdentifier playerId, PlayerIdentifier... roomPlayerIds) {
        return new RoomEvent.RoomEnteredEvent(ROOM, playerId, PROFILE, Set.of(roomPlayerIds), LATER);
    }

    private static RoomEvent.RoomLeftEvent left(PlayerIdentifier playerId) {
        return new RoomEvent.RoomLeftEvent(ROOM, playerId, RoomLeaveReason.LEFT, Set.of(ALICE, BOB), LATER);
    }

    private static RoomEvent.RoomRemindedEvent reminded(PlayerIdentifier playerId, PlayerIdentifier targetId,
                                                        Instant remindedAt) {
        return new RoomEvent.RoomRemindedEvent(ROOM, playerId, targetId, remindedAt,
                RoomRules.nextReminderAt(remindedAt));
    }

    /** Une salle d'appariement dont les deux joueurs sont présents, puis {@code next}. */
    private static List<Object> preparing(Object... next) {
        List<Object> events = new ArrayList<>(List.of(
                created(RoomOrigin.MATCHMAKING, BOB),
                entered(ALICE, ALICE, BOB),
                entered(BOB, ALICE, BOB),
                new RoomEvent.RoomAllPlayersPresentEvent(ROOM, NOW)));
        events.addAll(List.of(next));
        return events;
    }

    private static RoomEvent.RoomPlayersLoadedEvent playersLoaded() {
        return new RoomEvent.RoomPlayersLoadedEvent(ROOM, NOW);
    }

    private static RoomEvent.RoomPlayedQuestionsLoadedEvent playedQuestionsLoaded() {
        return new RoomEvent.RoomPlayedQuestionsLoadedEvent(ROOM, PlayedQuestions.none(), NOW);
    }

    private static RoomEvent.RoomQuestionsLoadedEvent questionsLoaded() {
        return new RoomEvent.RoomQuestionsLoadedEvent(ROOM, NO_QUESTIONS, NOW);
    }

    private static RoomEvent.RoomTopicAvailableEvent topicAvailable() {
        return new RoomEvent.RoomTopicAvailableEvent(ROOM, NOW);
    }

    private static RoomEvent.RoomCancelledEvent cancelled() {
        return new RoomEvent.RoomCancelledEvent(ROOM, ALICE, RoomCancelReason.PLAYER_CANCELLED, Set.of(ALICE, BOB),
                LATER);
    }

    private static List<Object> gameCreated() {
        return preparing(
                playersLoaded(),
                playedQuestionsLoaded(),
                questionsLoaded(),
                topicAvailable(),
                new RoomEvent.RoomGameCreatedEvent(ROOM, GAME, NOW));
    }
}
