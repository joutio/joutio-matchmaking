package com.joutio.matchmaking.domain.model;

/** Événements de la liste des salles d'un joueur, versionnés par le compteur de sa liste. */
public sealed interface RoomsByPlayerEventResponse {

    /** Une salle entre dans la liste (création, entrée du joueur) ; {@code room} : la salle à cet instant. */
    record Added(RoomResponse room) implements RoomsByPlayerEventResponse {
    }

    /** Une salle sort de la liste (état terminal). */
    record Removed(String roomId) implements RoomsByPlayerEventResponse {
    }
}
