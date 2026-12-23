package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record CommandBlockKey(
        @Column(name = "blocker_id", nullable = false) String blockerId,
        @Column(name = "blocked_id", nullable = false) String blockedId) implements Serializable {
}
