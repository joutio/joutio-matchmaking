package com.joutio.matchmaking.domain.model;

/**
 * Le plan d'un joueur pour les duels, fait d'identity recopié côté commande, et ses plafonds : défis envoyés en
 * attente, salons partagés en attente, salons contre le bot.
 */
public enum DuelPlan {
    FREE(5, 5, 5),
    PREMIUM(20, 20, 5);

    private final int pendingChallenges;
    private final int sharedRooms;
    private final int botRooms;

    DuelPlan(int pendingChallenges, int sharedRooms, int botRooms) {
        this.pendingChallenges = pendingChallenges;
        this.sharedRooms = sharedRooms;
        this.botRooms = botRooms;
    }

    public int pendingChallenges() {
        return pendingChallenges;
    }

    public int sharedRooms() {
        return sharedRooms;
    }

    public int botRooms() {
        return botRooms;
    }
}
