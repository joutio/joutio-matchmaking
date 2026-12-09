package com.joutio.matchmaking.domain.model;

/** Motif d'échec d'une recherche : la salle d'appariement n'a pas pu être créée ou préparée. */
public enum MatchmakingFailureReason {
    /** La salle d'appariement a échoué. */
    ROOM_FAILED,
    /** Accusé de création de la salle absent. */
    ROOM_CREATION_TIMEOUT,
    /** Erreur inattendue pendant l'appariement. */
    MATCHMAKING_ERROR
}
