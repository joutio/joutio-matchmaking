package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandOpenRoomJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandOpenRoomJpaRepository extends JpaRepository<CommandOpenRoomJpaEntity, String> {

    List<CommandOpenRoomJpaEntity> findByInitiatorId(String initiatorId);
}
