package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingClaimJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchmakingClaimJpaRepository extends JpaRepository<MatchmakingClaimJpaEntity, String> {
}
