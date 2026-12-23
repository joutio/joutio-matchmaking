package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Côté commande : le compte d'un joueur, supprimé ou suspendu (identity). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_account")
public class CommandPlayerAccountJpaEntity {

    @Id
    @Column(name = "player_id")
    private String playerId;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Column(name = "suspended", nullable = false)
    private boolean suspended;

    @Column(name = "suspended_until")
    private Instant suspendedUntil;
}
