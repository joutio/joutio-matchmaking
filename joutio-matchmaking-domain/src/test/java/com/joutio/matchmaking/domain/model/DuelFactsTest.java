package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DuelFactsTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final PlayerIdentifier CAROL = new PlayerIdentifier("carol");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final TopicIdentifier OTHER_TOPIC = new TopicIdentifier("topic-2");
    private static final GameIdentifier GAME = new GameIdentifier("game-1");

    @Test
    void anOpponent_isRefusedOnceDeleted_orWhileSuspended() {
        assertThrows(ChallengeProblems.OpponentDeletedProblem.class,
                () -> new DuelAccount(BOB, true, false, null).requireChallengeable(NOW));
        assertThrows(ChallengeProblems.OpponentSuspendedProblem.class,
                () -> new DuelAccount(BOB, false, true, NOW.plusSeconds(60)).requireChallengeable(NOW));
        assertDoesNotThrow(() -> new DuelAccount(BOB, false, true, NOW.minusSeconds(60)).requireChallengeable(NOW));
    }

    @Test
    void aPendingChallenge_blocksTheSamePairOnTheSameTopic_inEitherDirection() {
        PendingChallenges pending = new PendingChallenges(List.of(pending("c-1", BOB, ALICE, TOPIC)));
        assertThrows(ChallengeProblems.ChallengeAlreadyPendingProblem.class,
                () -> pending.requireNonePending(ALICE, BOB, TOPIC));
        assertDoesNotThrow(() -> pending.requireNonePending(ALICE, BOB, OTHER_TOPIC));
    }

    @Test
    void onlySentChallenges_countInTheQuotaOfThePlan() {
        List<PendingChallenge> values = new java.util.ArrayList<>();
        for (int index = 0; index < DuelPlan.FREE.pendingChallenges(); index++) {
            values.add(pending("sent-" + index, ALICE, CAROL, new TopicIdentifier("t-" + index)));
        }
        values.add(pending("received", BOB, ALICE, TOPIC));
        PendingChallenges pending = new PendingChallenges(values);
        ChallengeProblems.ChallengeQuotaExceededProblem problem = assertThrows(
                ChallengeProblems.ChallengeQuotaExceededProblem.class, () -> pending.requireQuota(ALICE, DuelPlan.FREE));
        assertEquals(5, problem.getContext().get("limit"));
        assertEquals(20, problem.getContext().get("premiumLimit"));
        assertDoesNotThrow(() -> pending.requireQuota(ALICE, DuelPlan.PREMIUM));
    }

    @Test
    void oneSharedRoomPerTopic_andBotRoomsHaveTheirOwnQuota() {
        OpenRooms rooms = new OpenRooms(List.of(
                new OpenRoom(new RoomIdentifier("r-1"), TOPIC, RoomOrigin.SHARED)));
        assertThrows(RoomProblems.RoomAlreadyOpenOnTopicProblem.class,
                () -> rooms.requireSharedRoomAllowed(TOPIC, DuelPlan.PREMIUM));
        assertDoesNotThrow(() -> rooms.requireSharedRoomAllowed(OTHER_TOPIC, DuelPlan.PREMIUM));
        assertDoesNotThrow(() -> rooms.requireBotRoomAllowed(DuelPlan.FREE));
    }

    @Test
    void aRematch_needsBothHumansOfTheSourceGame() {
        RematchSource source = new RematchSource(GAME, Set.of(ALICE, BOB), false);
        assertDoesNotThrow(() -> source.requireRematch(ALICE, BOB));
        assertThrows(ChallengeProblems.RematchNotAllowedProblem.class, () -> source.requireRematch(CAROL, BOB));
        assertThrows(ChallengeProblems.InvalidRematchProblem.class, () -> source.requireRematch(ALICE, CAROL));
        assertThrows(ChallengeProblems.InvalidRematchProblem.class,
                () -> new RematchSource(GAME, Set.of(ALICE), true).requireRematch(ALICE, BOB));
    }

    @Test
    void aBlockRelation_makesThePlayerUnavailable() {
        assertThrows(DuelProblems.PlayerUnavailableProblem.class,
                () -> new BlockRelations(Set.of(BOB)).requireNotBlockedWith(BOB));
        assertThrows(DuelProblems.TopicUnavailableProblem.class,
                () -> new PlayableTopic(TOPIC, false).requirePlayable());
    }

    private static PendingChallenge pending(String id, PlayerIdentifier challenger, PlayerIdentifier opponent,
                                            TopicIdentifier topic) {
        return new PendingChallenge(new ChallengeIdentifier(id), challenger, opponent, topic);
    }
}
