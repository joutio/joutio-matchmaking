package com.joutio.matchmaking.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * Règles de la salle : échéance de chaque étape (réponse à une invitation, attente des joueurs), cadence des relances
 * et nombre de questions d'une partie.
 */
public final class RoomRules {

    /** Une partie a une question par manche. */
    public static final int QUESTIONS_PER_GAME = 7;

    /** Réponse à un défi. */
    public static final Duration INVITATION_EXPIRY = Duration.ofHours(1);

    /** Réponse à une revanche : le lanceur attend sur l'écran de résultat. */
    public static final Duration REMATCH_INVITATION_EXPIRY = Duration.ofSeconds(10);

    /** Attente des deux joueurs dans une salle ouverte. */
    public static final Duration WAITING_EXPIRY = Duration.ofDays(1);

    /** Le lanceur renvoie son défi au plus toutes les 10 min. */
    public static final Duration INVITATION_REMINDER_COOLDOWN = Duration.ofMinutes(10);

    /** Un joueur présent appelle l'absent au plus toutes les 10 s. */
    public static final Duration PRESENCE_REMINDER_COOLDOWN = Duration.ofSeconds(10);

    private RoomRules() {
    }

    /** L'échéance d'une salle qui vient d'être créée. */
    public static Instant expiryAtCreation(RoomOrigin origin, Instant createdAt) {
        Duration expiry = switch (origin) {
            case CHALLENGE -> INVITATION_EXPIRY;
            case REMATCH -> REMATCH_INVITATION_EXPIRY;
            case SHARED, MATCHMAKING, BOT -> WAITING_EXPIRY;
        };
        return createdAt.plus(expiry);
    }

    /** La prochaine relance possible à cette étape, après une relance (ou l'envoi) à {@code since}. */
    public static Instant nextReminderAt(RoomReminderStage stage, Instant since) {
        if (stage == RoomReminderStage.INVITATION) {
            return since.plus(INVITATION_REMINDER_COOLDOWN);
        }
        return since.plus(PRESENCE_REMINDER_COOLDOWN);
    }
}
