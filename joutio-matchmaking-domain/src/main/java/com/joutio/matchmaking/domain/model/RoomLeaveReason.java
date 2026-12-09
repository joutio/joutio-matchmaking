package com.joutio.matchmaking.domain.model;

/** Pourquoi un joueur n'est plus présent dans une salle, constaté par le serveur. */
public enum RoomLeaveReason {
    /** Le joueur a quitté le salon. */
    LEFT,
    /** Le joueur est hors ligne. */
    OFFLINE
}
