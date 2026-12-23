package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : l'XP d'un joueur dans un sujet, par partie (progression). */
@Getter
@Setter
@Entity
@Table(name = "cmd_player_topic_xp")
public class CommandPlayerTopicXpJpaEntity {

    @EmbeddedId
    private CommandPlayerTopicXpKey id;

    @Column(name = "xp", nullable = false)
    private int xp;
}
