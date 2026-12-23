package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : le plan d'un joueur (identity). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_plan")
public class CommandPlayerPlanJpaEntity {

    @Id
    @Column(name = "player_id")
    private String playerId;

    @Column(name = "plan", nullable = false)
    private String plan;
}
