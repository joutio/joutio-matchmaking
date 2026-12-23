package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerTopicXpJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerTopicXpKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandPlayerTopicXpJpaRepository extends JpaRepository<CommandPlayerTopicXpJpaEntity, CommandPlayerTopicXpKey> {

    List<CommandPlayerTopicXpJpaEntity> findByIdPlayerIdAndIdTopicId(String playerId, String topicId);

    void deleteByIdPlayerId(String playerId);
}
