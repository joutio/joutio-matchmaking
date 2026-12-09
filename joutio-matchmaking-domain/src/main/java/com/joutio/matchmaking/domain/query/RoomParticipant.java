package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import org.jmolecules.architecture.cqrs.QueryModel;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un joueur d'une salle servie.
 *
 * @param remindableAt prochain appel possible de l'absent par ce joueur (« wizz »), {@code null} avant le premier
 */
@QueryModel
public record RoomParticipant(
        PlayerIdentifier playerId,
        RoomParticipantRole role,
        boolean present,
        @Nullable Instant remindableAt
) {

    RoomParticipant entered() {
        return new RoomParticipant(playerId, role, true, remindableAt);
    }

    RoomParticipant left() {
        return new RoomParticipant(playerId, role, false, remindableAt);
    }

    RoomParticipant reminded(Instant nextRemindableAt) {
        return new RoomParticipant(playerId, role, present, nextRemindableAt);
    }
}
