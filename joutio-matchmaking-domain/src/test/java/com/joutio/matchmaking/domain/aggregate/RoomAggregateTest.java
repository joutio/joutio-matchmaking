package com.joutio.matchmaking.domain.aggregate;

import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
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
    private static final PlayerIdentifier BOT = new PlayerIdentifier("joutio-bot");
    private static final GameIdentifier GAME = new GameIdentifier("game-1");
    private static final GameIdentifier SOURCE_GAME = new GameIdentifier("game-0");
    private static final PlayerSnapshot PROFILE =
            new PlayerSnapshot(new PlayerName("Alice"), Language.FR, new TopicXp(0), null);
    private static final DrawnQuestions NO_QUESTIONS = new DrawnQuestions(List.of());

    private final AggregateTestFixture<RoomAggregate> fixture = new AggregateTestFixture<>(RoomAggregate.class);

    /** Les participants sont des entités, égales par identité : la comparaison d'état d'Axon ne s'y applique pas. */
    @BeforeEach
    void setUp() {
        fixture.setReportIllegalStateChange(false);
    }

    // ── Création ──

    @Test
    void createShared_waitsForThePlayers() {
        fixture.givenNoPriorActivity()
                .when(create(RoomOrigin.SHARED, null))
                .expectEvents(created(RoomOrigin.SHARED, null, RoomStatus.WAITING_PLAYERS));
    }

    @Test
    void createChallenge_startsInvited_forAnHour() {
        fixture.givenNoPriorActivity()
                .when(create(RoomOrigin.CHALLENGE, BOB))
                .expectEvents(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED));
    }

    @Test
    void createRematch_expiresAfterTenSeconds_andCarriesTheSourceGame() {
        fixture.givenNoPriorActivity()
                .when(new RoomCommand.CreateRoomCommand(ROOM, TOPIC, ALICE, BOB, RoomOrigin.REMATCH, null,
                        SOURCE_GAME, NOW))
                .expectEvents(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.REMATCH, null,
                        SOURCE_GAME, RoomStatus.INVITED, NOW.plusSeconds(10), NOW));
    }

    @Test
    void createBot_entersTheBotAtOnce_withItsDifficulty() {
        fixture.givenNoPriorActivity()
                .when(new RoomCommand.CreateRoomCommand(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.HARD,
                        null, NOW))
                .expectEvents(
                        new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.HARD,
                                null, RoomStatus.WAITING_PLAYERS, NOW.plus(RoomRules.WAITING_EXPIRY), NOW),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW));
    }

    @Test
    void createBot_withoutDifficulty_playsNormal() {
        fixture.givenNoPriorActivity()
                .when(new RoomCommand.CreateRoomCommand(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, null, null, NOW))
                .expectEvents(
                        new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, BOT, RoomOrigin.BOT, BotDifficulty.NORMAL,
                                null, RoomStatus.WAITING_PLAYERS, NOW.plus(RoomRules.WAITING_EXPIRY), NOW),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW));
    }

    @Test
    void createShared_withAnInvitee_isRefused() {
        fixture.givenNoPriorActivity()
                .when(create(RoomOrigin.SHARED, BOB))
                .expectException(RoomProblems.RoomInvalidInvitationProblem.class);
    }

    @Test
    void createChallenge_withoutInvitee_isRefused() {
        fixture.givenNoPriorActivity()
                .when(create(RoomOrigin.CHALLENGE, null))
                .expectException(RoomProblems.RoomInvalidInvitationProblem.class);
    }

    @Test
    void createChallenge_againstSelf_isRefused() {
        fixture.givenNoPriorActivity()
                .when(create(RoomOrigin.CHALLENGE, ALICE))
                .expectException(RoomProblems.RoomSelfInvitationProblem.class);
    }

    // ── Invitation ──

    @Test
    void accept_byInvitee_opensTheRoomForADay() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.AcceptRoomInvitationCommand(ROOM, BOB, LATER))
                .expectEvents(new RoomEvent.RoomAcceptedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE,
                        LATER.plus(RoomRules.WAITING_EXPIRY), LATER));
    }

    @Test
    void accept_twice_isIdempotent() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), accepted())
                .when(new RoomCommand.AcceptRoomInvitationCommand(ROOM, BOB, LATER))
                .expectNoEvents();
    }

    @Test
    void accept_byAnotherPlayer_isRefused() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.AcceptRoomInvitationCommand(ROOM, CAROL, LATER))
                .expectException(RoomProblems.RoomNotInvitedProblem.class);
    }

    @Test
    void accept_ofADeclinedInvitation_isRefused() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), declined())
                .when(new RoomCommand.AcceptRoomInvitationCommand(ROOM, BOB, LATER))
                .expectException(RoomProblems.RoomNotInvitationProblem.class);
    }

    @Test
    void accept_ofAMatchmakingRoom_isRefused() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.AcceptRoomInvitationCommand(ROOM, BOB, LATER))
                .expectException(RoomProblems.RoomNotInvitedProblem.class);
    }

    @Test
    void decline_byInvitee_endsTheRoom() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.DeclineRoomInvitationCommand(ROOM, BOB, LATER))
                .expectEvents(new RoomEvent.RoomDeclinedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE, LATER));
    }

    @Test
    void decline_twice_isIdempotent() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), declined())
                .when(new RoomCommand.DeclineRoomInvitationCommand(ROOM, BOB, LATER))
                .expectNoEvents();
    }

    @Test
    void decline_afterAcceptance_isRefused() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), accepted())
                .when(new RoomCommand.DeclineRoomInvitationCommand(ROOM, BOB, LATER))
                .expectException(RoomProblems.RoomNotInvitationProblem.class);
    }

    @Test
    void invitation_refusesEveryEntry() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(enter(ALICE))
                .expectException(RoomProblems.RoomInvitationPendingProblem.class);
    }

    @Test
    void invitationReminder_isRefusedBeforeTenMinutes() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, NOW.plus(Duration.ofMinutes(9))))
                .expectException(RoomProblems.RoomReminderCooldownProblem.class);
    }

    @Test
    void invitationReminder_afterTenMinutes_resendsTheInvitation() {
        Instant remindedAt = NOW.plus(Duration.ofMinutes(10));
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, remindedAt))
                .expectEvents(new RoomEvent.RoomRemindedEvent(ROOM, ALICE, BOB, RoomReminderStage.INVITATION, TOPIC,
                        null, NOW.plus(RoomRules.INVITATION_EXPIRY), remindedAt,
                        remindedAt.plus(RoomRules.INVITATION_REMINDER_COOLDOWN)));
    }

    @Test
    void invitationReminder_byInvitee_isRefused() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.RemindRoomCommand(ROOM, BOB, NOW.plus(Duration.ofHours(1))))
                .expectException(RoomProblems.RoomReminderNotAllowedProblem.class);
    }

    // ── Présence ──

    @Test
    void initiatorEntry_marksItsPresenceOnly() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), accepted())
                .when(enter(ALICE))
                .expectEvents(entered(ALICE, ALICE, BOB));
    }

    @Test
    void secondEntry_startsThePreparation() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB))
                .when(enter(BOB))
                .expectEvents(entered(BOB, ALICE, BOB), new RoomEvent.RoomAllPlayersPresentEvent(ROOM, LATER));
    }

    @Test
    void entryTwice_isIdempotent() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB))
                .when(enter(ALICE))
                .expectNoEvents();
    }

    @Test
    void namedRoom_refusesAnOutsider() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(enter(CAROL))
                .expectException(RoomProblems.RoomNotInvitedProblem.class);
    }

    @Test
    void sharedRoom_letsTheFirstGuestIn_andRefusesAThird() {
        fixture.given(created(RoomOrigin.SHARED, null, RoomStatus.WAITING_PLAYERS))
                .when(enter(BOB))
                .expectEvents(entered(BOB, ALICE, BOB));
        fixture.given(created(RoomOrigin.SHARED, null, RoomStatus.WAITING_PLAYERS), entered(BOB, ALICE, BOB))
                .when(enter(CAROL))
                .expectException(RoomProblems.RoomAlreadyFullProblem.class);
    }

    @Test
    void botRoom_humanEntryStartsThePreparation() {
        fixture.given(created(RoomOrigin.BOT, BOT, RoomStatus.WAITING_PLAYERS),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW))
                .when(enter(ALICE))
                .expectEvents(
                        new RoomEvent.RoomEnteredEvent(ROOM, ALICE, PROFILE, Set.of(ALICE), LATER),
                        new RoomEvent.RoomAllPlayersPresentEvent(ROOM, LATER));
    }

    @Test
    void leave_clearsPresenceBeforePreparation() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.LEFT, LATER))
                .expectEvents(new RoomEvent.RoomLeftEvent(ROOM, ALICE, RoomLeaveReason.LEFT, Set.of(ALICE, BOB),
                        LATER));
    }

    @Test
    void reentry_afterLeave_isAllowedBeforePreparation() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB),
                        left(ALICE))
                .when(enter(ALICE))
                .expectEvents(entered(ALICE, ALICE, BOB));
    }

    @Test
    void leave_whenAlreadyAbsent_isANoOp() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.OFFLINE, LATER))
                .expectNoEvents();
    }

    @Test
    void leave_oncePreparationStarted_isIgnored() {
        fixture.given(preparing())
                .when(new RoomCommand.LeaveRoomCommand(ROOM, ALICE, RoomLeaveReason.OFFLINE, LATER))
                .expectNoEvents();
    }

    @Test
    void leave_byAnOutsider_isRefused() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.LeaveRoomCommand(ROOM, CAROL, RoomLeaveReason.LEFT, LATER))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    // ── Appel de l'absent ──

    @Test
    void presenceReminder_callsTheAbsentInvitee() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER))
                .expectEvents(presenceReminded(ALICE, BOB, LATER));
    }

    @Test
    void presenceReminder_isSymmetric() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(BOB, ALICE, BOB))
                .when(new RoomCommand.RemindRoomCommand(ROOM, BOB, LATER))
                .expectEvents(presenceReminded(BOB, ALICE, LATER));
    }

    @Test
    void presenceReminder_byAnAbsentPlayer_isRefused() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER))
                .expectException(RoomProblems.RoomReminderNotAllowedProblem.class);
    }

    @Test
    void presenceReminder_inASharedRoomWithoutGuest_isUnavailable() {
        fixture.given(created(RoomOrigin.SHARED, null, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER))
                .expectException(RoomProblems.RoomReminderUnavailableProblem.class);
    }

    @Test
    void presenceReminder_byAnOutsider_isRefused() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.RemindRoomCommand(ROOM, CAROL, LATER))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    @Test
    void presenceReminder_keepsItsCadence() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB),
                        presenceReminded(ALICE, BOB, LATER))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER.plusSeconds(9)))
                .expectException(RoomProblems.RoomReminderCooldownProblem.class);
        Instant again = LATER.plus(RoomRules.PRESENCE_REMINDER_COOLDOWN);
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), entered(ALICE, ALICE, BOB),
                        presenceReminded(ALICE, BOB, LATER))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, again))
                .expectEvents(presenceReminded(ALICE, BOB, again));
    }

    @Test
    void presenceReminder_inABotRoom_isUnavailable() {
        fixture.given(created(RoomOrigin.BOT, BOT, RoomStatus.WAITING_PLAYERS),
                        new RoomEvent.RoomEnteredEvent(ROOM, BOT, null, Set.of(ALICE), NOW),
                        new RoomEvent.RoomEnteredEvent(ROOM, ALICE, PROFILE, Set.of(ALICE), NOW))
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER))
                .expectException(RoomProblems.RoomReminderUnavailableProblem.class);
    }

    @Test
    void reminder_oncePreparationStarted_isIgnored() {
        fixture.given(preparing())
                .when(new RoomCommand.RemindRoomCommand(ROOM, ALICE, LATER))
                .expectNoEvents();
    }

    // ── Préparation ──

    @Test
    void preparation_advancesStepByStep() {
        fixture.given(preparing())
                .when(new RoomCommand.MarkRoomPlayersLoadedCommand(ROOM, LATER))
                .expectEvents(new RoomEvent.RoomPlayersLoadedEvent(ROOM, LATER));
        fixture.given(preparing(playersLoaded()))
                .when(new RoomCommand.MarkRoomPlayedQuestionsLoadedCommand(ROOM, PlayedQuestions.none(), LATER))
                .expectEvents(new RoomEvent.RoomPlayedQuestionsLoadedEvent(ROOM, PlayedQuestions.none(), LATER));
        fixture.given(preparing(playersLoaded(), playedQuestionsLoaded()))
                .when(new RoomCommand.MarkRoomQuestionsLoadedCommand(ROOM, NO_QUESTIONS, LATER))
                .expectEvents(new RoomEvent.RoomQuestionsLoadedEvent(ROOM, NO_QUESTIONS, LATER));
        fixture.given(preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded()))
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM, LATER))
                .expectEvents(new RoomEvent.RoomTopicAvailableEvent(ROOM, LATER));
        fixture.given(preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), topicAvailable()))
                .when(new RoomCommand.MarkRoomGameCreatedCommand(ROOM, GAME, LATER))
                .expectEvents(new RoomEvent.RoomGameCreatedEvent(ROOM, GAME, LATER));
    }

    @Test
    void preparationSteps_outOfOrder_areIgnored() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.MarkRoomPlayersLoadedCommand(ROOM, LATER))
                .expectNoEvents();
        fixture.given(preparing())
                .when(new RoomCommand.MarkRoomQuestionsLoadedCommand(ROOM, NO_QUESTIONS, LATER))
                .expectNoEvents();
        fixture.given(preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), topicAvailable()))
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM, LATER))
                .expectNoEvents();
    }

    @Test
    void topicAvailable_afterCancellation_isIgnored() {
        fixture.given(preparing(playersLoaded(), playedQuestionsLoaded(), questionsLoaded(), cancelled()))
                .when(new RoomCommand.MarkRoomTopicAvailableCommand(ROOM, LATER))
                .expectNoEvents();
    }

    @Test
    void complete_endsTheRoom_withOriginAndInitiator() {
        fixture.given(gameCreated())
                .when(new RoomCommand.CompleteRoomCommand(ROOM, GAME, LATER))
                .expectEvents(new RoomEvent.RoomCompletedEvent(ROOM, GAME, RoomOrigin.MATCHMAKING, ALICE,
                        Set.of(ALICE, BOB), LATER));
    }

    @Test
    void complete_beforeTheGameIsCreated_isIgnored() {
        fixture.given(preparing())
                .when(new RoomCommand.CompleteRoomCommand(ROOM, GAME, LATER))
                .expectNoEvents();
    }

    // ── Fin ──

    @Test
    void cancel_byInitiator_endsTheRoom_evenDuringPreparation() {
        fixture.given(preparing())
                .when(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.PLAYER_CANCELLED, LATER))
                .expectEvents(cancelled());
    }

    @Test
    void cancel_byTheInvitee_isRefused() {
        fixture.given(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS))
                .when(new RoomCommand.CancelRoomCommand(ROOM, BOB, RoomCancelReason.PLAYER_CANCELLED, LATER))
                .expectException(RoomProblems.PlayerNotInRoomProblem.class);
    }

    @Test
    void cancel_ofAnEndedRoom_isANoOp() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), declined())
                .when(new RoomCommand.CancelRoomCommand(ROOM, ALICE, RoomCancelReason.PLAYER_BLOCKED, LATER))
                .expectNoEvents();
    }

    @Test
    void fail_keepsItsReason() {
        fixture.given(preparing())
                .when(new RoomCommand.FailRoomCommand(ROOM, RoomFailureReason.QUESTION_DRAW_TIMEOUT, LATER))
                .expectEvents(new RoomEvent.RoomFailedEvent(ROOM, RoomFailureReason.QUESTION_DRAW_TIMEOUT, LATER));
    }

    @Test
    void expiry_ofAnInvitation_endsTheRoom() {
        Instant expiredAt = NOW.plus(RoomRules.INVITATION_EXPIRY);
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED))
                .when(new RoomCommand.ExpireRoomCommand(ROOM, expiredAt))
                .expectEvents(new RoomEvent.RoomExpiredEvent(ROOM, Set.of(ALICE, BOB), expiredAt));
    }

    @Test
    void expiry_beforeTheDeadlineOfTheCurrentStage_isIgnored() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), accepted())
                .when(new RoomCommand.ExpireRoomCommand(ROOM, NOW.plus(RoomRules.INVITATION_EXPIRY)))
                .expectNoEvents();
    }

    @Test
    void purge_deletesTheRoom() {
        fixture.given(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), declined())
                .when(new RoomCommand.PurgeRoomCommand(ROOM, LATER))
                .expectEvents(new RoomEvent.RoomPurgedEvent(ROOM, LATER))
                .expectMarkedDeleted();
    }

    // ── Faits de départ ──

    private static RoomCommand.CreateRoomCommand create(RoomOrigin origin, PlayerIdentifier inviteeId) {
        return new RoomCommand.CreateRoomCommand(ROOM, TOPIC, ALICE, inviteeId, origin, null, null, NOW);
    }

    private static RoomCommand.EnterRoomCommand enter(PlayerIdentifier playerId) {
        return new RoomCommand.EnterRoomCommand(ROOM, playerId, PROFILE, LATER);
    }

    private static RoomEvent.RoomCreatedEvent created(RoomOrigin origin, PlayerIdentifier inviteeId,
                                                      RoomStatus status) {
        BotDifficulty botDifficulty = null;
        if (origin == RoomOrigin.BOT) {
            botDifficulty = BotDifficulty.NORMAL;
        }
        return new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, inviteeId, origin, botDifficulty, null, status,
                RoomRules.expiryAtCreation(origin, NOW), NOW);
    }

    private static RoomEvent.RoomAcceptedEvent accepted() {
        return new RoomEvent.RoomAcceptedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE,
                NOW.plus(RoomRules.WAITING_EXPIRY), NOW);
    }

    private static RoomEvent.RoomDeclinedEvent declined() {
        return new RoomEvent.RoomDeclinedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE, NOW);
    }

    private static RoomEvent.RoomEnteredEvent entered(PlayerIdentifier playerId, PlayerIdentifier... roomPlayerIds) {
        return new RoomEvent.RoomEnteredEvent(ROOM, playerId, PROFILE, Set.of(roomPlayerIds), LATER);
    }

    private static RoomEvent.RoomLeftEvent left(PlayerIdentifier playerId) {
        return new RoomEvent.RoomLeftEvent(ROOM, playerId, RoomLeaveReason.LEFT, Set.of(ALICE, BOB), LATER);
    }

    private static RoomEvent.RoomRemindedEvent presenceReminded(PlayerIdentifier playerId, PlayerIdentifier targetId,
                                                                Instant remindedAt) {
        return new RoomEvent.RoomRemindedEvent(ROOM, playerId, targetId, RoomReminderStage.PRESENCE, TOPIC, null,
                NOW.plus(RoomRules.WAITING_EXPIRY), remindedAt,
                remindedAt.plus(RoomRules.PRESENCE_REMINDER_COOLDOWN));
    }

    /** Une salle d'appariement dont les deux joueurs sont présents, puis {@code next}. */
    private static List<Object> preparing(Object... next) {
        List<Object> events = new ArrayList<>(List.of(
                created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS),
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
