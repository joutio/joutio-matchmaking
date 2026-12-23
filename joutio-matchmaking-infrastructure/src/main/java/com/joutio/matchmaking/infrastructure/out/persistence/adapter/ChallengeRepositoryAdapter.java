package com.joutio.matchmaking.infrastructure.out.persistence.adapter;

import com.joutio.matchmaking.application.port.out.ChallengeRepositoryPort;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.ChallengeJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.ChallengeJpaRepository;
import com.joutio.microservice.core.domain.model.search.SortDirection;
import com.joutio.microservice.core.infrastructure.adapter.AnnotationSearchableEntity;
import com.joutio.microservice.core.infrastructure.adapter.JpaSearchAdapter;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.request.SortRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Les défis servis, en table {@code challenge_entry}. */
@Component
@SecondaryAdapter
public class ChallengeRepositoryAdapter implements ChallengeRepositoryPort {

    private static final Set<ChallengeStatus> SETTLED = Arrays.stream(ChallengeStatus.values())
            .filter(ChallengeStatus::isTerminal)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(ChallengeStatus.class)));
    private static final SortRequest MOST_RECENT_FIRST = new SortRequest("createdAt", SortDirection.DESC);

    private final ChallengeJpaRepository challenges;
    private final JpaSearchAdapter<ChallengeJpaEntity> catalog;

    public ChallengeRepositoryAdapter(ChallengeJpaRepository challenges) {
        this.challenges = challenges;
        this.catalog = new JpaSearchAdapter<>(challenges, new AnnotationSearchableEntity(ChallengeJpaEntity.class),
                List.of(MOST_RECENT_FIRST));
    }

    @Override
    @Transactional
    public void save(Challenge challenge) {
        challenges.save(toEntity(challenge));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Challenge> findById(ChallengeIdentifier challengeId) {
        return challenges.findById(challengeId.value()).map(ChallengeRepositoryAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchResponse<Challenge> search(SearchRequest request) {
        return catalog.findAll(request).map(ChallengeRepositoryAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Challenge> findPendingByPlayer(PlayerIdentifier playerId) {
        return challenges.findByStatusAndPlayer(ChallengeStatus.PENDING, playerId.value())
                .stream()
                .map(ChallengeRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Challenge> findPendingBetween(PlayerIdentifier playerId, PlayerIdentifier otherPlayerId) {
        return findPendingByPlayer(playerId)
                .stream()
                .filter(challenge -> challenge.involves(otherPlayerId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChallengeIdentifier> findPendingExpiredBefore(Instant before) {
        return challenges.findByStatusAndExpiresAtBefore(ChallengeStatus.PENDING, before)
                .stream()
                .map(row -> new ChallengeIdentifier(row.getChallengeId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChallengeIdentifier> findAcceptedUpdatedBefore(Instant before) {
        return challenges.findByStatusInAndUpdatedAtBefore(Set.of(ChallengeStatus.ACCEPTED), before)
                .stream()
                .map(row -> new ChallengeIdentifier(row.getChallengeId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChallengeIdentifier> findSettledUpdatedBefore(Instant before) {
        return challenges.findByStatusInAndUpdatedAtBefore(SETTLED, before)
                .stream()
                .map(row -> new ChallengeIdentifier(row.getChallengeId()))
                .toList();
    }

    @Override
    @Transactional
    public void deleteById(ChallengeIdentifier challengeId) {
        challenges.deleteById(challengeId.value());
    }

    private static ChallengeJpaEntity toEntity(Challenge challenge) {
        ChallengeJpaEntity entity = new ChallengeJpaEntity();
        entity.setChallengeId(challenge.challengeId().value());
        entity.setChallengerId(challenge.challengerId().value());
        entity.setOpponentId(challenge.opponentId().value());
        entity.setTopicId(challenge.topicId().value());
        if (challenge.sourceGameId() != null) {
            entity.setSourceGameId(challenge.sourceGameId().value());
        }
        entity.setStatus(challenge.status());
        if (challenge.roomId() != null) {
            entity.setRoomId(challenge.roomId().value());
        }
        entity.setCancelReason(challenge.cancelReason());
        entity.setExpiresAt(challenge.expiresAt());
        entity.setRemindableAt(challenge.remindableAt());
        entity.setCreatedAt(challenge.createdAt());
        entity.setUpdatedAt(challenge.updatedAt());
        entity.setVersion(challenge.version());
        return entity;
    }

    private static Challenge toDomain(ChallengeJpaEntity entity) {
        return Challenge.builder()
                .challengeId(new ChallengeIdentifier(entity.getChallengeId()))
                .challengerId(new PlayerIdentifier(entity.getChallengerId()))
                .opponentId(new PlayerIdentifier(entity.getOpponentId()))
                .topicId(new TopicIdentifier(entity.getTopicId()))
                .sourceGameId(entity.getSourceGameId() == null ? null : new GameIdentifier(entity.getSourceGameId()))
                .status(entity.getStatus())
                .roomId(entity.getRoomId() == null ? null : new RoomIdentifier(entity.getRoomId()))
                .cancelReason(entity.getCancelReason())
                .expiresAt(entity.getExpiresAt())
                .remindableAt(entity.getRemindableAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }
}
