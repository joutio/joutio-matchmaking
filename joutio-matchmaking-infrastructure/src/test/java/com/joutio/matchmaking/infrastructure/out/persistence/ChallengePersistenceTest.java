package com.joutio.matchmaking.infrastructure.out.persistence;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.infrastructure.out.persistence.adapter.ChallengeRepositoryAdapter;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.ChallengeJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.ChallengeJpaRepository;
import com.joutio.microservice.core.domain.model.search.FilterOperator;
import com.joutio.microservice.core.infrastructure.in.api.request.FilterRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.PageRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** La recherche des défis sur le vrai schéma : filtres sur le statut (enum), le joueur et la revanche, tri par défaut. */
@Testcontainers
@DataJpaTest(properties = {
        "spring.flyway.locations=classpath:db/migration/matchmaking,classpath:db/migration/axon",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = ChallengePersistenceTest.Persistence.class)
class ChallengePersistenceTest {

    @Configuration
    @EntityScan(basePackageClasses = ChallengeJpaEntity.class)
    @EnableJpaRepositories(basePackageClasses = ChallengeJpaRepository.class)
    @Import(ChallengeRepositoryAdapter.class)
    static class Persistence {
    }

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final Instant AT = Instant.parse("2026-12-22T10:00:00Z");

    @Autowired
    private ChallengeRepositoryAdapter challenges;

    @Test
    void the_pending_challenges_received_by_a_player_come_newest_first() {
        challenges.save(challenge("c1", ChallengeStatus.PENDING, null, AT));
        challenges.save(challenge("c2", ChallengeStatus.PENDING, "g1", AT.plusSeconds(60)));
        challenges.save(challenge("c3", ChallengeStatus.DECLINED, null, AT.plusSeconds(120)));

        SearchResponse<Challenge> received = challenges.search(SearchRequest.of(List.of(
                new FilterRequest("opponentId", FilterOperator.EQUALS, ALICE.value(), null, null),
                new FilterRequest("status", FilterOperator.EQUALS, ChallengeStatus.PENDING.name(), null, null)),
                null, new PageRequest(0, 10)));

        assertThat(received.content()).extracting(challenge -> challenge.challengeId().value())
                .containsExactly("c2", "c1");
        assertThat(received.totalElements()).isEqualTo(2);
    }

    @Test
    void the_rematches_are_the_challenges_with_a_source_game() {
        challenges.save(challenge("c4", ChallengeStatus.PENDING, null, AT));
        challenges.save(challenge("c5", ChallengeStatus.PENDING, "g2", AT));

        SearchResponse<Challenge> rematches = challenges.search(SearchRequest.of(List.of(
                new FilterRequest("status", FilterOperator.IN, null, null, List.of("PENDING", "ACCEPTED")),
                new FilterRequest("sourceGameId", FilterOperator.NOT_BLANK, null, null, null)),
                null, new PageRequest(0, 10)));

        assertThat(rematches.content()).extracting(challenge -> challenge.challengeId().value()).contains("c5")
                .doesNotContain("c4");
    }

    private static Challenge challenge(String id, ChallengeStatus status, @Nullable String sourceGameId, Instant at) {
        GameIdentifier source = null;
        if (sourceGameId != null) {
            source = new GameIdentifier(sourceGameId);
        }
        return Challenge.builder()
                .challengeId(new ChallengeIdentifier(id))
                .challengerId(BOB)
                .opponentId(ALICE)
                .topicId(new TopicIdentifier("t1"))
                .sourceGameId(source)
                .status(status)
                .expiresAt(at.plusSeconds(3600))
                .createdAt(at)
                .updatedAt(at)
                .version(0)
                .build();
    }
}
