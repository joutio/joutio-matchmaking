package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerAccountJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandPlayerAccountJpaRepository extends JpaRepository<CommandPlayerAccountJpaEntity, String> {
}
