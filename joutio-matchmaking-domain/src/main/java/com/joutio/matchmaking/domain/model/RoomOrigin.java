package com.joutio.matchmaking.domain.model;

/**
 * Origine d'une salle, fixée à sa création. Elle décide du second joueur :
 * <ul>
 *   <li>défi et revanche : un invité nommé, qui accepte d'abord ({@link #requiresAcceptance()}) ;</li>
 *   <li>salon partagé : le premier qui entre par le lien ;</li>
 *   <li>appariement : un invité nommé, qui a consenti en cherchant ;</li>
 *   <li>entraînement : le bot, invité nommé et présent dès la création ({@link #inviteePresentAtCreation()}).</li>
 * </ul>
 */
public enum RoomOrigin {
    /** Salon privé ouvert par un joueur, rejoint par lien. */
    SHARED,
    /** Défi nominatif. */
    CHALLENGE,
    /** Défi lancé depuis le résultat d'une partie. */
    REMATCH,
    /** Appariement public. */
    MATCHMAKING,
    /** Entraînement contre le bot. */
    BOT;

    /** L'invité doit accepter avant d'entrer : la salle commence en {@code INVITED}. */
    public boolean requiresAcceptance() {
        return this == CHALLENGE || this == REMATCH;
    }

    /** L'invité est nommé à la création. */
    public boolean namesInvitee() {
        return this != SHARED;
    }

    /** L'invité est le bot, présent dès la création ; il ne compte pas parmi les joueurs humains de la salle. */
    public boolean inviteePresentAtCreation() {
        return this == BOT;
    }
}
