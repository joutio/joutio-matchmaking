package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Côté commande : un défi en attente (matchmaking). */
@Getter
@Setter
@Entity
@Table(name = "cmd_open_challenge")
public class CommandOpenChallengeJpaEntity {

    @Id
    @Column(name = "challenge_id")
    private String challengeId;

    @Column(name = "challenger_id", nullable = false)
    private String challengerId;

    @Column(name = "opponent_id", nullable = false)
    private String opponentId;

    @Column(name = "topic_id", nullable = false)
    private String topicId;
}
