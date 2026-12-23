package com.joutio.matchmaking.application.entity;

import com.joutio.matchmaking.application.aggregate.RoomAggregate;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/** Un joueur de la salle : son rôle, sa présence et son dernier appel de l'absent (« wizz »). */
public class RoomParticipantEntity implements Entity<RoomAggregate, PlayerIdentifier> {

    private final PlayerIdentifier playerId;
    private final RoomParticipantRole role;
    private boolean present;
    private @Nullable Instant remindedAt;

    public RoomParticipantEntity(PlayerIdentifier playerId, RoomParticipantRole role) {
        this.playerId = playerId;
        this.role = role;
    }

    @Override
    public PlayerIdentifier getId() {
        return playerId;
    }

    public RoomParticipantRole role() {
        return role;
    }

    public boolean present() {
        return present;
    }

    public @Nullable Instant remindedAt() {
        return remindedAt;
    }

    public void enter() {
        present = true;
    }

    public void leave() {
        present = false;
    }

    public void remind(Instant at) {
        remindedAt = at;
    }
}
