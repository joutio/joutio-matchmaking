package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface MatchmakingJpaRepository extends JpaRepository<MatchmakingJpaEntity, String> {

    List<MatchmakingJpaEntity> findByTopicIdAndStatusAndPlayerIdNotAndRatingBetween(String topicId,
                                                                                   MatchmakingStatus status,
                                                                                   String playerId,
                                                                                   int minRating,
                                                                                   int maxRating);

    List<MatchmakingJpaEntity> findByPlayerIdAndStatus(String playerId, MatchmakingStatus status);

    List<MatchmakingJpaEntity> findByStatusAndDeadlineAtBefore(MatchmakingStatus status, Instant before);

    List<MatchmakingJpaEntity> findByStatusNotAndUpdatedAtBefore(MatchmakingStatus status, Instant before);
}
