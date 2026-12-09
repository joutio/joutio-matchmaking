package com.joutio.matchmaking.domain.model;

import java.time.Duration;

/** Règles de l'appariement public. */
public final class MatchmakingRules {

    /** Fenêtre de recherche d'un adversaire humain, sans repli bot : passé ce délai, la recherche expire. */
    public static final Duration SEARCH_WINDOW = Duration.ofSeconds(10);

    /** Écart d'Elo accepté entre deux adversaires. */
    public static final int RATING_WINDOW = 400;

    private MatchmakingRules() {
    }
}
