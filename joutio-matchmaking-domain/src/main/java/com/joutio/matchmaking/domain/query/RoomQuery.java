package com.joutio.matchmaking.domain.query;

/**
 * Queries de la salle.
 */
public interface RoomQuery {

    record GetRoomById(String roomId) implements RoomQuery {
    }

    /** Salles non terminales du joueur : invitations reçues et envoyées, salles en attente ou en préparation. */
    record GetMyOpenRooms(String playerId) implements RoomQuery {
    }

    /**
     * Une salle en ressource ({@link com.joutio.matchmaking.domain.model.RoomResponse}), puis sa valeur entière à chaque
     * changement public.
     */
    record GetRoomQuery(String roomId) implements RoomQuery {
    }

    /**
     * Salles non terminales du joueur ({@link com.joutio.matchmaking.domain.model.RoomsByPlayerResponse}), puis chaque
     * entrée ou sortie en {@code EventEnvelope<RoomsByPlayerEventResponse>}.
     */
    record GetRoomsByPlayerQuery(String playerId) implements RoomQuery {
    }

    /** Flux de la salle : l'historique, puis chaque événement émis au commit (vue vivante). */
    record GetRoomEventsQuery(String roomId) implements RoomQuery {
    }
}
