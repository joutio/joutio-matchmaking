package com.joutio.matchmaking.application.projection;

import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.AccountDeletionIdentifier;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.identity.domain.identifier.UserPremiumIdentifier;
import com.joutio.matchmaking.application.port.out.DuelFactsRepositoryPort;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class DuelFactsProjectorTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");

    private final DuelFactsRepositoryPort facts = Mockito.mock(DuelFactsRepositoryPort.class);
    private final DuelFactsProjector projector = new DuelFactsProjector(facts);

    @Test
    void anExpiredPremium_bringsThePlayerBackToFree() {
        projector.on(new UserEvent.UserPremiumExpiredEvent(new UserIdentifier(ALICE.value()),
                new UserPremiumIdentifier("premium-1"), NOW));

        verify(facts).savePlan(ALICE, DuelPlan.FREE);
    }

    @Test
    void aDeletedAccount_isForgotten() {
        projector.on(new UserEvent.UserAccountDeletedEvent(new UserIdentifier(ALICE.value()),
                new AccountDeletionIdentifier("deletion-1"), NOW));

        verify(facts).forget(ALICE);
    }

    @Test
    void anIssuedChallenge_isPending_untilItsAnswer() {
        ChallengeEvent.ChallengeIssuedEvent issued = new ChallengeEvent.ChallengeIssuedEvent(CHALLENGE, ALICE, BOB,
                TOPIC, null, ChallengeRules.expiryAt(null, NOW), NOW);
        projector.on(issued);
        verify(facts).saveOpenChallenge(new PendingChallenge(CHALLENGE, ALICE, BOB, TOPIC));

        projector.on(new ChallengeEvent.ChallengeRemindedEvent(CHALLENGE, ALICE, BOB, TOPIC, null, NOW, NOW, NOW));
        verify(facts, never()).deleteOpenChallenge(any());

        projector.on(new ChallengeEvent.ChallengeDeclinedEvent(CHALLENGE, ALICE, BOB, TOPIC, NOW));
        verify(facts).deleteOpenChallenge(CHALLENGE);
    }

    @Test
    void onlySharedAndBotRooms_areOpenForTheQuotas_untilTheirPlayersMeet() {
        projector.on(new RoomEvent.RoomCreatedEvent(ROOM, TOPIC, ALICE, null, RoomOrigin.SHARED, null, null,
                RoomRules.expiryAtCreation(NOW), NOW));
        verify(facts).saveOpenRoom(ALICE, new OpenRoom(ROOM, TOPIC, RoomOrigin.SHARED));

        projector.on(new RoomEvent.RoomCreatedEvent(new RoomIdentifier("room-2"), TOPIC, ALICE, BOB,
                RoomOrigin.MATCHMAKING, null, null, RoomRules.expiryAtCreation(NOW), NOW));
        verify(facts, never()).saveOpenRoom(ALICE, new OpenRoom(new RoomIdentifier("room-2"), TOPIC,
                RoomOrigin.MATCHMAKING));

        projector.on(new RoomEvent.RoomAllPlayersPresentEvent(ROOM, NOW));
        verify(facts).deleteOpenRoom(ROOM);
    }
}
