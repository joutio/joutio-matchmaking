package com.joutio.matchmaking.domain.model;

/** Le rôle d'un joueur dans une salle. */
public enum RoomParticipantRole {
    /** Le joueur qui a ouvert la salle. */
    INITIATOR,
    /** Le second joueur, nommé à la création (défi, revanche, appariement, bot). */
    INVITEE,
    /** Le second joueur d'un salon partagé, entré par le lien. */
    GUEST
}
