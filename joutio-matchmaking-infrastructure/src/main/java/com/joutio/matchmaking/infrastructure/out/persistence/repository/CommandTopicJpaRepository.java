package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandTopicJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandTopicJpaRepository extends JpaRepository<CommandTopicJpaEntity, String> {
}
