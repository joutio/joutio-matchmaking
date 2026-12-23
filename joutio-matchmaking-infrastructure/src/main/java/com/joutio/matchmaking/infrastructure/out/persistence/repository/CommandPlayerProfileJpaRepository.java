package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerProfileJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandPlayerProfileJpaRepository extends JpaRepository<CommandPlayerProfileJpaEntity, String> {
}
