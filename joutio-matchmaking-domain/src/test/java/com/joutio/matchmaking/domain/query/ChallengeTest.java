package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChallengeTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(30);
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");

    @Test
    void anIssuedChallenge_isPending_andRemindableAfterTheCooldown() {
        Challenge challenge = Challenge.issued(issued(), 0);
        assertEquals(ChallengeStatus.PENDING, challenge.status());
        assertEquals(ChallengeRules.nextReminderAt(NOW), challenge.remindableAt());
        assertTrue(challenge.involves(BOB));
    }

    @Test
    void anAcceptedChallenge_waitsForItsRoom_andIsNoLongerRemindable() {
        Challenge accepted = Challenge.issued(issued(), 0)
                .apply(new ChallengeEvent.ChallengeAcceptedEvent(CHALLENGE, ALICE, BOB, TOPIC, null, LATER), 1);
        assertEquals(ChallengeStatus.ACCEPTED, accepted.status());
        assertNull(accepted.roomId());
        assertNull(accepted.remindableAt());
        assertEquals(1, accepted.version());

        Challenge opened = accepted.apply(
                new ChallengeEvent.ChallengeRoomOpenedEvent(CHALLENGE, ALICE, BOB, TOPIC, ROOM, LATER), 2);
        assertEquals(ChallengeStatus.ROOM_OPENED, opened.status());
        assertEquals(ROOM, opened.roomId());

        Challenge failed = accepted.apply(new ChallengeEvent.ChallengeFailedEvent(CHALLENGE, ALICE, BOB, LATER), 2);
        assertEquals(ChallengeStatus.FAILED, failed.status());
        assertNull(failed.roomId());
    }

    @Test
    void aCancelledChallenge_keepsItsReason() {
        Challenge cancelled = Challenge.issued(issued(), 0)
                .apply(new ChallengeEvent.ChallengeCancelledEvent(CHALLENGE, ALICE, BOB,
                        ChallengeCancelReason.PLAYER_BLOCKED, LATER), 1);
        assertEquals(ChallengeStatus.CANCELLED, cancelled.status());
        assertEquals(ChallengeCancelReason.PLAYER_BLOCKED, cancelled.cancelReason());
    }

    private static ChallengeEvent.ChallengeIssuedEvent issued() {
        return new ChallengeEvent.ChallengeIssuedEvent(CHALLENGE, ALICE, BOB, TOPIC, null,
                ChallengeRules.expiryAt(null, NOW), NOW);
    }
}
