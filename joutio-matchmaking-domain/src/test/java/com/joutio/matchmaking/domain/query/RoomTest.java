package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(30);
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final GameIdentifier GAME = new GameIdentifier("game-1");

    @Test
    void anInvitation_canBeRemindedLater_andItsAcceptanceWaitsForThePlayers() {
        Room invited = Room.created(created(RoomOrigin.CHALLENGE, BOB, RoomStatus.INVITED), 0);
        assertEquals(RoomRules.nextReminderAt(RoomReminderStage.INVITATION, NOW), invited.remindableAt());
        assertEquals(List.of(
                new RoomParticipant(ALICE, RoomParticipantRole.INITIATOR, false, null),
                new RoomParticipant(BOB, RoomParticipantRole.INVITEE, false, null)), invited.participants());

        Instant expiresAt = LATER.plus(RoomRules.WAITING_EXPIRY);
        Room accepted = invited.apply(new RoomEvent.RoomAcceptedEvent(ROOM, TOPIC, ALICE, BOB, RoomOrigin.CHALLENGE,
                expiresAt, LATER), 1);
        assertEquals(RoomStatus.WAITING_PLAYERS, accepted.status());
        assertEquals(expiresAt, accepted.expiresAt());
        assertNull(accepted.remindableAt());
        assertEquals(1, accepted.version());
    }

    @Test
    void theFirstPlayerByTheLink_becomesAPresentGuest_untilLeaving() {
        Room shared = Room.created(created(RoomOrigin.SHARED, null, RoomStatus.WAITING_PLAYERS), 0);
        Room entered = shared.apply(new RoomEvent.RoomEnteredEvent(ROOM, BOB, null, Set.of(ALICE, BOB), LATER), 1);
        assertEquals(new RoomParticipant(BOB, RoomParticipantRole.GUEST, true, null), entered.participants().get(1));
        assertTrue(entered.includes(BOB));

        Room left = entered.apply(new RoomEvent.RoomLeftEvent(ROOM, BOB, RoomLeaveReason.LEFT, Set.of(ALICE, BOB),
                LATER), 2);
        assertEquals(new RoomParticipant(BOB, RoomParticipantRole.GUEST, false, null), left.participants().get(1));
    }

    @Test
    void aPresenceReminder_keepsTheCadenceOfItsPlayer() {
        Room room = Room.created(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), 0);
        Instant remindableAt = LATER.plus(RoomRules.PRESENCE_REMINDER_COOLDOWN);
        Room reminded = room.apply(new RoomEvent.RoomRemindedEvent(ROOM, ALICE, BOB, RoomReminderStage.PRESENCE,
                TOPIC, null, NOW, LATER, remindableAt), 1);
        assertEquals(remindableAt, reminded.participants().getFirst().remindableAt());
    }

    @Test
    void aFailedRoom_keepsItsReason_andACompletedOne_itsGame() {
        Room room = Room.created(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), 0);
        Room failed = room.apply(new RoomEvent.RoomFailedEvent(ROOM, RoomFailureReason.TOPIC_UNAVAILABLE, LATER), 1);
        assertEquals(RoomFailureReason.TOPIC_UNAVAILABLE, failed.failureReason());

        Room completed = room.apply(new RoomEvent.RoomCompletedEvent(ROOM, GAME, RoomOrigin.MATCHMAKING, ALICE,
                Set.of(ALICE, BOB), LATER), 1);
        assertEquals(RoomStatus.COMPLETED, completed.status());
        assertEquals(GAME, completed.gameId());
    }

    @Test
    void aTopicCheck_onlyMovesTheVersion() {
        Room room = Room.created(created(RoomOrigin.MATCHMAKING, BOB, RoomStatus.WAITING_PLAYERS), 0);
        Room checked = room.apply(new RoomEvent.RoomTopicAvailableEvent(ROOM, LATER), 4);
        assertEquals(room.status(), checked.status());
        assertEquals(4, checked.version());
    }

    private static RoomEvent.RoomCreatedEvent created(RoomOrigin origin, PlayerIdentifier inviteeId,
                                                      RoomStatus status) {
        return new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, inviteeId, origin, null, null, status,
                RoomRules.expiryAtCreation(origin, NOW), NOW);
    }
}
