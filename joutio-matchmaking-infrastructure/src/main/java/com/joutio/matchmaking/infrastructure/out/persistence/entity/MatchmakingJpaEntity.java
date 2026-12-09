package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Une recherche servie, qui fait aussi le pool d'appariement ({@code SEARCHING}). */
@Getter
@Setter
@Entity
@Table(name = "matchmaking_entry")
public class MatchmakingJpaEntity {

    @Id
    @Column(name = "matchmaking_id")
    private String matchmakingId;

    @Column(name = "player_id", nullable = false)
    private String playerId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Column(name = "rating", nullable = false)
    private int rating;

    /** Langues du joueur, codes ISO 639-1 séparés par des virgules ({@code fr,en}). */
    @Column(name = "languages", nullable = false)
    private String languages;

    @Column(name = "opponent_id")
    private String opponentId;

    @Column(name = "room_id")
    private String roomId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MatchmakingStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "deadline_at", nullable = false)
    private Instant deadlineAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "version", nullable = false)
    private long version;
}
