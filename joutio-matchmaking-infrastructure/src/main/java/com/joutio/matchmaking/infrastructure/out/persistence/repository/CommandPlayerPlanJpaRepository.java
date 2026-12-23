package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerPlanJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandPlayerPlanJpaRepository extends JpaRepository<CommandPlayerPlanJpaEntity, String> {
}
