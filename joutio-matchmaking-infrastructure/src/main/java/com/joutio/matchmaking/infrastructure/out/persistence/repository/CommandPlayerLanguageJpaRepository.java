package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerLanguageJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandPlayerLanguageJpaRepository extends JpaRepository<CommandPlayerLanguageJpaEntity, String> {
}
