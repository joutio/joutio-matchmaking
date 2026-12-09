package com.joutio.matchmaking.domain.model;

/** Motif d'annulation d'une recherche. */
public enum MatchmakingCancelReason {
    /** Le joueur annule la recherche. */
    PLAYER_CANCELLED,
    /** Le joueur a quitté l'écran de recherche ou est hors ligne. */
    PLAYER_LEFT,
    /** Le joueur a supprimé son compte. */
    ACCOUNT_DELETED
}
