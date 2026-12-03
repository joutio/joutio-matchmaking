package com.joutio.matchmaking.domain.query;

/**
 * Queries de la salle.
 */
public interface RoomQuery {

    /**
     * Une salle ({@link com.joutio.matchmaking.domain.model.Room}), {@code null} tant que la projection ne l'a pas
     * écrite ou après sa purge, puis ses {@code RoomEvent} en {@code EventEnvelope}.
     */
    record GetRoomQuery(String roomId) implements RoomQuery {
    }

    /**
     * Salles non terminales du joueur (invitations reçues et envoyées, salles en attente ou en préparation), lues une
     * fois : chacune se suit ensuite par {@link GetRoomQuery}.
     */
    record GetRoomsByPlayerQuery(String playerId) implements RoomQuery {
    }
}
