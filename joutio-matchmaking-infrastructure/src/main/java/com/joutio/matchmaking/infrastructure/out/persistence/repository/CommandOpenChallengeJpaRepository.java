package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandOpenChallengeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandOpenChallengeJpaRepository extends JpaRepository<CommandOpenChallengeJpaEntity, String> {

    List<CommandOpenChallengeJpaEntity> findByChallengerIdOrOpponentId(String challengerId, String opponentId);
}
