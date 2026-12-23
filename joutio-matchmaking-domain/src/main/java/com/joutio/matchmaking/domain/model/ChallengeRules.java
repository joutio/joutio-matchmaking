package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;

/** Règles d'un défi : échéance de la réponse et cadence des relances. */
public final class ChallengeRules {

    /** Réponse à un défi. */
    public static final Duration EXPIRY = Duration.ofHours(1);

    /** Réponse à une revanche : le lanceur attend sur l'écran de résultat. */
    public static final Duration REMATCH_EXPIRY = Duration.ofSeconds(10);

    /** Le lanceur renvoie son défi au plus toutes les 10 min. */
    public static final Duration REMINDER_COOLDOWN = Duration.ofMinutes(10);

    private ChallengeRules() {
    }

    /** L'échéance d'un défi lancé à {@code issuedAt} ; une revanche porte sa partie d'origine. */
    public static Instant expiryAt(@Nullable GameIdentifier sourceGameId, Instant issuedAt) {
        if (sourceGameId != null) {
            return issuedAt.plus(REMATCH_EXPIRY);
        }
        return issuedAt.plus(EXPIRY);
    }

    /** La prochaine relance possible après l'envoi ou une relance à {@code since}. */
    public static Instant nextReminderAt(Instant since) {
        return since.plus(REMINDER_COOLDOWN);
    }
}
