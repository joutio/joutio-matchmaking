package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : un salon partagé ou bot qui attend ses joueurs (matchmaking). */
@Getter
@Setter
@Entity
@Table(name = "cmd_open_room")
public class CommandOpenRoomJpaEntity {

    @Id
    @Column(name = "room_id")
    private String roomId;

    @Column(name = "initiator_id", nullable = false)
    private String initiatorId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;

    @Column(name = "origin", nullable = false)
    private String origin;
}
