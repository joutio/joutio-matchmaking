package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandTopicQuestionJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommandTopicQuestionJpaRepository extends JpaRepository<CommandTopicQuestionJpaEntity, String> {

    List<CommandTopicQuestionJpaEntity> findByTopicIdAndApprovedTrue(String topicId);
}
