package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.domain.query.ChallengeQuery;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Optional;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChallengeProjectionTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
    private static final ChallengeIdentifier CHALLENGE = new ChallengeIdentifier("challenge-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final ChallengeEvent.ChallengeIssuedEvent ISSUED = new ChallengeEvent.ChallengeIssuedEvent(
            CHALLENGE, ALICE, BOB, new TopicIdentifier("topic-1"), null, ChallengeRules.expiryAt(null, NOW), NOW);

    private final ChallengeRepositoryPort challenges = Mockito.mock(ChallengeRepositoryPort.class);
    private final QueryUpdateEmitter emitter = Mockito.mock(QueryUpdateEmitter.class);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final ChallengeProjection projection =
            new ChallengeProjection(challenges, emitter, new ChallengeMetrics(meterRegistry));

    @Test
    void anIssuedChallenge_isSaved_pushedWhole_andCounted() {
        projection.on(ISSUED, 0);

        verify(challenges).save(Challenge.issued(ISSUED, 0));
        verify(emitter).emit(eq(ChallengeQuery.WatchChallengesQuery.class), any(), eq(Challenge.issued(ISSUED, 0)));
        assertThat(count("SENT")).isEqualTo(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void aChallenge_isPushedToTheSubscriptionsOfItsTwoPlayers() {
        projection.on(ISSUED, 0);

        ArgumentCaptor<Predicate<ChallengeQuery.WatchChallengesQuery>> filter =
                ArgumentCaptor.forClass(Predicate.class);
        verify(emitter).emit(eq(ChallengeQuery.WatchChallengesQuery.class), filter.capture(),
                eq(Challenge.issued(ISSUED, 0)));
        assertThat(filter.getValue().test(new ChallengeQuery.WatchChallengesQuery(ALICE))).isTrue();
        assertThat(filter.getValue().test(new ChallengeQuery.WatchChallengesQuery(BOB))).isTrue();
        assertThat(filter.getValue().test(new ChallengeQuery.WatchChallengesQuery(new PlayerIdentifier("carol"))))
                .isFalse();
    }

    @Test
    void anAnswer_appliesToTheServedChallenge_andCountsItsOutcome() {
        ChallengeEvent.ChallengeDeclinedEvent declined = new ChallengeEvent.ChallengeDeclinedEvent(CHALLENGE, ALICE,
                BOB, ISSUED.topicId(), NOW);
        when(challenges.findById(CHALLENGE)).thenReturn(Optional.of(Challenge.issued(ISSUED, 0)));

        projection.on(declined, 1);

        verify(challenges).save(Challenge.issued(ISSUED, 0).apply(declined, 1));
        assertThat(count("DECLINED")).isEqualTo(1);
    }

    @Test
    void aPurge_deletesTheChallenge() {
        projection.on(new ChallengeEvent.ChallengePurgedEvent(CHALLENGE, ALICE, BOB, NOW));

        verify(challenges).deleteById(CHALLENGE);
        verifyNoInteractions(emitter);
    }

    private double count(String outcome) {
        Counter counter = meterRegistry.find(ChallengeMetrics.METRIC).tag("outcome", outcome).counter();
        if (counter == null) {
            return 0;
        }
        return counter.count();
    }
}
