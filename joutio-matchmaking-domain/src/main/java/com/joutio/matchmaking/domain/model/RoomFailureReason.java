package com.joutio.matchmaking.domain.model;

/**
 * Motif d'échec d'une salle ({@code RoomFailedEvent}). Un motif par étape de préparation et par nature d'échec (erreur
 * ou délai dépassé) : il dit où chercher, et le client en tire son message.
 */
public enum RoomFailureReason {
    /** Historique des questions jouées (game) en erreur. */
    PLAYED_QUESTIONS_FAILED,
    /** Historique des questions jouées (game) sans réponse dans le délai d'étape. */
    PLAYED_QUESTIONS_TIMEOUT,
    /** Tirage des questions (theme) en erreur. */
    QUESTION_DRAW_FAILED,
    /** Tirage des questions (theme) sans réponse dans le délai d'étape. */
    QUESTION_DRAW_TIMEOUT,
    /** Moins de questions que de manches dans les langues des joueurs. */
    TOPIC_NOT_AVAILABLE_IN_LANGUAGE,
    /** Le sujet n'est plus publié au moment de lancer la partie. */
    TOPIC_UNAVAILABLE,
    /** Vérification du sujet (theme) en erreur ou hors délai. */
    TOPIC_CHECK_FAILED,
    /** Accusé de création de la partie (game) absent. */
    GAME_CREATION_TIMEOUT,
    /** Préparation sans progrès au-delà du filet du balayeur. */
    ROOM_PREPARATION_STALLED,
    /** Erreur inattendue pendant la préparation. */
    ROOM_PREPARATION_FAILED
}
