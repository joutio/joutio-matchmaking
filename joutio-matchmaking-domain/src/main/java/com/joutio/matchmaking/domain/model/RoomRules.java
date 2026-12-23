package com.joutio.matchmaking.domain.model;

import java.time.Duration;
import java.time.Instant;

/** Règles de la salle : échéance de l'attente des joueurs, cadence des appels et nombre de questions d'une partie. */
public final class RoomRules {

    /** Une partie a une question par manche. */
    public static final int QUESTIONS_PER_GAME = 7;

    /** Attente des deux joueurs dans une salle ouverte. */
    public static final Duration WAITING_EXPIRY = Duration.ofDays(1);

    /** Un joueur présent appelle l'absent au plus toutes les 10 s. */
    public static final Duration PRESENCE_REMINDER_COOLDOWN = Duration.ofSeconds(10);

    private RoomRules() {
    }

    /** L'échéance d'une salle qui vient d'être créée. */
    public static Instant expiryAtCreation(Instant createdAt) {
        return createdAt.plus(WAITING_EXPIRY);
    }

    /** Le prochain appel possible après un appel à {@code since}. */
    public static Instant nextReminderAt(Instant since) {
        return since.plus(PRESENCE_REMINDER_COOLDOWN);
    }
}
