package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Une salle servie : une ligne par salle, ses joueurs en lignes filles. Purgée après sa rétention. */
@Getter
@Setter
@Entity
@Table(name = "room_entry")
public class RoomJpaEntity {

    @Id
    @Column(name = "room_id")
    private String roomId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false)
    private RoomOrigin origin;

    @Enumerated(EnumType.STRING)
    @Column(name = "bot_difficulty")
    private BotDifficulty botDifficulty;

    @Column(name = "source_game_id")
    private String sourceGameId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RoomStatus status;

    @Column(name = "game_id")
    private String gameId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "remindable_at")
    private Instant remindableAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_reason")
    private RoomFailureReason failureReason;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "version", nullable = false)
    private long version;

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("position")
    private List<RoomParticipantJpaEntity> participants = new ArrayList<>();
}
