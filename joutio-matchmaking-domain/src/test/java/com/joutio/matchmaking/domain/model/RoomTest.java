package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.event.RoomEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomTest {

    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final Room invited = Room.created(new RoomEvent.RoomCreatedEvent("r1", "t1", "alice", "bob", false, null,
            RoomOrigin.CHALLENGE, null, RoomStatus.INVITED, AT.plusSeconds(3600), AT), 0);

    @Test
    void an_invitation_can_be_reminded_later() {
        assertEquals(RoomStatus.INVITED, invited.status());
        assertNotNull(invited.remindableAt());
    }

    @Test
    void an_acceptance_waits_for_the_players() {
        Room accepted = invited.apply(new RoomEvent.RoomAcceptedEvent("r1", "t1", "alice", "bob",
                RoomOrigin.CHALLENGE, AT.plusSeconds(600), AT), 1);

        assertEquals(RoomStatus.WAITING_PLAYERS, accepted.status());
        assertNull(accepted.remindableAt());
        assertEquals(1, accepted.version());
    }

    @Test
    void the_first_player_by_the_link_becomes_the_participant() {
        Room shared = invited.toBuilder().opponentId(null).status(RoomStatus.WAITING_PLAYERS).build();

        Room entered = shared.apply(new RoomEvent.RoomEnteredEvent("r1", "carol", null, AT, "p1",
                Set.of("alice", "carol")), 2);

        assertEquals("carol", entered.participantId());
        assertTrue(entered.participantPresent());
        assertFalse(entered.initiatorPresent());
    }

    @Test
    void a_leaving_player_is_no_longer_present() {
        Room present = invited.toBuilder().initiatorPresent(true).build();

        Room left = present.apply(new RoomEvent.RoomLeftEvent("r1", "alice", AT, "p1", null, Set.of("alice")), 3);

        assertFalse(left.initiatorPresent());
    }

    @Test
    void a_presence_reminder_keeps_the_cadence_of_its_player() {
        Room reminded = invited.apply(new RoomEvent.RoomRemindedEvent("r1", "alice", "bob",
                RoomReminderStage.PRESENCE, "t1", null, AT.plusSeconds(600), AT, AT.plusSeconds(30)), 5);

        assertEquals("alice", reminded.presenceRemindedBy());
        assertEquals(AT.plusSeconds(30), reminded.presenceRemindableAt());
        assertEquals(invited.remindableAt(), reminded.remindableAt());
    }

    @Test
    void a_failed_room_keeps_its_reason() {
        Room failed = invited.apply(new RoomEvent.RoomFailedEvent("r1", "TOPIC_UNAVAILABLE", AT), 6);

        assertEquals(RoomStatus.FAILED, failed.status());
        assertEquals("TOPIC_UNAVAILABLE", failed.failureReason());
    }

    @Test
    void a_completed_room_keeps_its_game() {
        Room completed = invited.apply(new RoomEvent.RoomCompletedEvent("r1", "g1", RoomOrigin.CHALLENGE, "alice",
                Set.of("alice", "bob"), AT), 7);

        assertEquals(RoomStatus.COMPLETED, completed.status());
        assertEquals("g1", completed.gameId());
    }

    @Test
    void an_internal_step_only_moves_the_version() {
        Room confirmed = invited.apply(new RoomEvent.RoomTopicAvailabilityConfirmedEvent("r1", AT), 4);

        assertEquals(4, confirmed.version());
        assertSame(invited.status(), confirmed.status());
        assertEquals(invited.updatedAt(), confirmed.updatedAt());
    }
}
