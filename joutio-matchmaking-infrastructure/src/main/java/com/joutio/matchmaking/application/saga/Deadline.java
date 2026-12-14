package com.joutio.matchmaking.application.saga;

import java.time.Duration;

/**
 * Noms et durées opérationnelles des deadlines des salles et des recherches. Les échéances métier (invitation, attente,
 * fenêtre de recherche) sont dans {@code RoomRules} et {@code MatchmakingRules}, et arrivent portées par les événements.
 */
public interface Deadline {

    /** Échéance de l'étape en cours d'une salle ({@code expiresAt}). */
    String ROOM_EXPIRY = "room-expiry";

    /** Accusé {@code GameCreatedEvent} attendu après l'envoi de {@code CreateGameCommand}. */
    String ROOM_GAME_CREATION = "room-game-creation";
    Duration ROOM_GAME_CREATION_TIMEOUT = Duration.ofSeconds(30);

    /** Délai d'une requête de préparation (questions jouées, tirage, sujet). */
    Duration ROOM_PREPARATION_STEP_TIMEOUT = Duration.ofSeconds(10);

    /** Une salle terminée est gardée ce temps, puis purgée. */
    String ROOM_PURGE = "room-purge";
    Duration ROOM_RETENTION = Duration.ofMinutes(2);

    /** Balayeur : une salle en préparation sans changement depuis ce délai a perdu sa saga. */
    Duration ROOM_PREPARATION_STALL = Duration.ofMinutes(1);

    /** Balayeur : marge au-delà d'une échéance ou d'une rétention avant de rattraper une deadline perdue. */
    Duration ROOM_SWEEP_GRACE = Duration.ofMinutes(10);

    /** Fin de la fenêtre de recherche ({@code deadlineAt}). */
    String MATCHMAKING_SEARCH = "matchmaking-search";

    /** Relecture périodique du pool tant que la recherche n'a pas trouvé d'adversaire. */
    String MATCHMAKING_RETRY = "matchmaking-retry";
    Duration MATCHMAKING_RETRY_INTERVAL = Duration.ofMillis(500);

    /** Accusé {@code RoomCreatedEvent} attendu après la création de la salle d'appariement. */
    String MATCHMAKING_ROOM_CREATION = "matchmaking-room-creation";
    Duration MATCHMAKING_ROOM_CREATION_TIMEOUT = Duration.ofSeconds(30);

    /** Une recherche terminée est gardée ce temps, puis purgée. */
    String MATCHMAKING_PURGE = "matchmaking-purge";
    Duration MATCHMAKING_RETENTION = Duration.ofMinutes(2);

    /** Balayeur : marge au-delà de l'échéance d'une recherche avant de l'expirer. */
    Duration MATCHMAKING_EXPIRY_GRACE = Duration.ofSeconds(30);

    /** Balayeur : marge au-delà de la rétention d'une recherche avant de la purger. */
    Duration MATCHMAKING_SWEEP_GRACE = Duration.ofMinutes(10);
}
