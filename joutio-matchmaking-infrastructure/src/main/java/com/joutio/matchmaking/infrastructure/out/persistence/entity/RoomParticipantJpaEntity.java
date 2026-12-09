package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Un joueur d'une salle : son rôle, sa présence et la cadence de son appel de l'absent. Table des salles d'un joueur. */
@Getter
@Setter
@Entity
@Table(name = "room_participant")
public class RoomParticipantJpaEntity {

    /** {@code roomId:playerId}. */
    @Id
    @Column(name = "id")
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private RoomJpaEntity room;

    @Column(name = "player_id", nullable = false)
    private String playerId;

    /** Rang dans la salle : l'initiateur d'abord. */
    @Column(name = "position", nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private RoomParticipantRole role;

    @Column(name = "present", nullable = false)
    private boolean present;

    @Column(name = "remindable_at")
    private Instant remindableAt;
}
