package com.joutio.matchmaking.domain.model;

/** Motif d'annulation d'une salle, toujours au nom de son initiateur. */
public enum RoomCancelReason {
    /** L'initiateur annule. */
    PLAYER_CANCELLED,
    /** Un blocage entre les deux joueurs met fin à la salle. */
    PLAYER_BLOCKED,
    /** Un joueur de la salle a supprimé son compte. */
    ACCOUNT_DELETED
}
