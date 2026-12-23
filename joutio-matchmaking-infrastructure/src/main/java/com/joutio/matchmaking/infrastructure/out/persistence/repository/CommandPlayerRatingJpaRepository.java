package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerRatingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandPlayerRatingJpaRepository extends JpaRepository<CommandPlayerRatingJpaEntity, String> {
}
