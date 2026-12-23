package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : la langue d'un joueur (player). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_language")
public class CommandPlayerLanguageJpaEntity {

    @Id
    @Column(name = "player_id")
    private String playerId;

    @Column(name = "language", nullable = false)
    private String language;
}
