package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import com.joutio.matchmaking.domain.model.RoomOrigin;

import com.joutio.matchmaking.domain.model.RoomStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Projection de la salle. Les états terminaux sont conservés le temps de la rétention puis purgés par la saga. */
@Setter
@Getter
@Entity
@Table(name = "room_entry", indexes = {
        @Index(name = "idx_room_initiator", columnList = "initiator_id"),
        @Index(name = "idx_room_opponent", columnList = "opponent_id"),
        @Index(name = "idx_room_participant", columnList = "participant_id"),
        @Index(name = "idx_room_status", columnList = "status")
})
public class RoomEntity {

    @Id
    @Column(name = "room_id", nullable = false)
    private String roomId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Column(name = "initiator_id", nullable = false)
    private String initiatorId;

    @Column(name = "opponent_id")
    private String opponentId;

    @Column(name = "participant_id")
    private String participantId;

    @Column(name = "game_id")
    private String gameId;

    @Column(name = "vs_bot", nullable = false)
    private boolean vsBot;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 20)
    private RoomOrigin origin;

    @Column(name = "source_game_id")
    private String sourceGameId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RoomStatus status;

    @Column(name = "initiator_present", nullable = false)
    private boolean initiatorPresent;

    @Column(name = "participant_present", nullable = false)
    private boolean participantPresent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "remindable_at")
    private Instant remindableAt;

    @Column(name = "presence_reminded_by")
    private String presenceRemindedBy;

    @Column(name = "presence_remindable_at")
    private Instant presenceRemindableAt;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "version", nullable = false)
    private long version;
}
