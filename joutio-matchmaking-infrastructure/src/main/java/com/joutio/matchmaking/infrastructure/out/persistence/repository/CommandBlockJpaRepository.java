package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandBlockJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandBlockKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandBlockJpaRepository extends JpaRepository<CommandBlockJpaEntity, CommandBlockKey> {

    List<CommandBlockJpaEntity> findByIdBlockerIdOrIdBlockedId(String blockerId, String blockedId);

    void deleteByIdBlockerId(String blockerId);

    void deleteByIdBlockedId(String blockedId);
}
