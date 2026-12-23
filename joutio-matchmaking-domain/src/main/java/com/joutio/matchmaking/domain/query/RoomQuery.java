package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;

/** Requêtes des salles. */
public sealed interface RoomQuery {

    /** Une salle ({@link Room}), {@code null} avant sa projection ou après sa purge, puis sa valeur à chaque changement. */
    record GetRoomQuery(RoomIdentifier roomId) implements RoomQuery {
    }

    /**
     * Les salles non terminées du joueur (en attente ou en préparation), les plus récentes d'abord. Lecture seule : la
     * veille passe par {@link WatchRoomsQuery}.
     */
    record GetRoomsByPlayerQuery(PlayerIdentifier playerId) implements RoomQuery {
    }

    /**
     * Veille des salles du joueur : aucune valeur initiale ({@code null}), puis chaque salle du joueur qui change, tout
     * statut ({@link Room}).
     */
    record WatchRoomsQuery(PlayerIdentifier playerId) implements RoomQuery {
    }
}
