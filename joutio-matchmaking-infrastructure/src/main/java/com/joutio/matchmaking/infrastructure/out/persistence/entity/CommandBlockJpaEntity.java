package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : un blocage entre deux joueurs (player). */
@Getter
@Setter
@Entity
@Table(name = "cmd_block")
public class CommandBlockJpaEntity {

    @EmbeddedId
    private CommandBlockKey id;
}
