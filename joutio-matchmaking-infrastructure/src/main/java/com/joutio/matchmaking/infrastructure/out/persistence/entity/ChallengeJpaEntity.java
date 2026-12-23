package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.microservice.core.domain.model.search.FieldType;
import com.joutio.microservice.core.domain.model.search.Searchable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Un défi servi : une ligne par défi, purgée après sa rétention. */
@Getter
@Setter
@Entity
@Table(name = "challenge_entry")
public class ChallengeJpaEntity {

    @Id
    @Column(name = "challenge_id")
    private String challengeId;

    @Searchable(type = FieldType.STRING)
    @Column(name = "challenger_id", nullable = false)
    private String challengerId;

    @Searchable(type = FieldType.STRING)
    @Column(name = "opponent_id", nullable = false)
    private String opponentId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Searchable(type = FieldType.STRING)
    @Column(name = "source_game_id")
    private String sourceGameId;

    @Searchable(type = FieldType.STRING)
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ChallengeStatus status;

    @Column(name = "room_id")
    private String roomId;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_reason")
    private ChallengeCancelReason cancelReason;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "remindable_at")
    private Instant remindableAt;

    @Searchable(type = FieldType.DATE)
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "version", nullable = false)
    private long version;
}
