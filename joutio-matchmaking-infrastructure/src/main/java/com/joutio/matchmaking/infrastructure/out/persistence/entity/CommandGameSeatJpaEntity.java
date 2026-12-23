package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : les sièges d'une partie (game). */
@Getter
@Setter
@Entity
@Table(name = "cmd_game_seat")
public class CommandGameSeatJpaEntity {

    @Id
    @Column(name = "game_id")
    private String gameId;

    @Column(name = "player1_id", nullable = false)
    private String player1Id;

    @Column(name = "player2_id", nullable = false)
    private String player2Id;

    @Column(name = "player2_bot", nullable = false)
    private boolean player2Bot;
}
