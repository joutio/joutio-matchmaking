package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record CommandPlayerTopicXpKey(
        @Column(name = "player_id", nullable = false) String playerId,
        @Column(name = "topic_id", nullable = false) String topicId,
        @Column(name = "game_id", nullable = false) String gameId) implements Serializable {
}
