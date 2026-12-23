package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Côté commande : l'Elo d'un joueur après son dernier duel (progression). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_rating")
public class CommandPlayerRatingJpaEntity {

    @Id
    @Column(name = "player_id")
    private String playerId;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;
}
