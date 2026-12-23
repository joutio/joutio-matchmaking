package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : le pseudonyme d'un joueur (player). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_profile")
public class CommandPlayerProfileJpaEntity {

    @Id
    @Column(name = "player_id")
    private String playerId;

    @Column(name = "pseudonym", nullable = false)
    private String pseudonym;
}
