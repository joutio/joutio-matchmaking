package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : un sujet, publié ou non (theme). */
@Getter
@Setter
@Entity
@Table(name = "cmd_topic")
public class CommandTopicJpaEntity {

    @Id
    @Column(name = "topic_id")
    private String topicId;

    @Column(name = "published", nullable = false)
    private boolean published;
}
