package com.joutio.matchmaking.domain.model;

/** Motif d'annulation d'un défi, toujours au nom de son lanceur. */
public enum ChallengeCancelReason {
    /** Le lanceur retire son défi. */
    PLAYER_CANCELLED,
    /** Un blocage entre les deux joueurs met fin au défi. */
    PLAYER_BLOCKED,
    /** Un des deux joueurs a supprimé son compte. */
    ACCOUNT_DELETED
}
