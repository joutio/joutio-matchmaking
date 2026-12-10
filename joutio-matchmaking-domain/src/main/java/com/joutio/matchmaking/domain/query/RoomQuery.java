package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

/** Requêtes des salles. */
public sealed interface RoomQuery {

    /** Une salle ({@link Room}), {@code null} avant sa projection ou après sa purge, puis sa valeur à chaque changement. */
    record GetRoomQuery(RoomIdentifier roomId) implements RoomQuery {
    }

    /**
     * Les salles non terminées du joueur (invitations reçues et envoyées, salles en attente ou en préparation), les plus
     * récentes d'abord, lues une fois : chacune se suit ensuite par {@link GetRoomQuery}.
     */
    record GetRoomsByPlayerQuery(PlayerIdentifier playerId) implements RoomQuery {
    }
}
