package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.ChallengeJpaEntity;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface ChallengeJpaRepository extends JpaRepository<ChallengeJpaEntity, String>,
        JpaSpecificationExecutor<ChallengeJpaEntity> {

    @Query("""
            select c from ChallengeJpaEntity c
            where c.status = :status and (c.challengerId = :playerId or c.opponentId = :playerId)
            order by c.createdAt desc
            """)
    List<ChallengeJpaEntity> findByStatusAndPlayer(@Param("status") ChallengeStatus status,
                                                   @Param("playerId") String playerId);

    List<ChallengeJpaEntity> findByStatusAndExpiresAtBefore(ChallengeStatus status, Instant before);

    List<ChallengeJpaEntity> findByStatusInAndUpdatedAtBefore(Collection<ChallengeStatus> statuses, Instant before);
}
