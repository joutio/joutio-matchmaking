package com.joutio.matchmaking.domain.model;

/**
 * Statut d'un défi : en attente de la réponse de l'adversaire, accepté le temps que son salon s'ouvre, puis un état
 * terminal, gardé jusqu'à sa purge.
 */
public enum ChallengeStatus {
    PENDING,
    /** L'adversaire a accepté : le salon des deux joueurs se prépare ({@code ChallengeRoomSaga}). */
    ACCEPTED,
    /** Le salon des deux joueurs est ouvert. */
    ROOM_OPENED,
    /** Le salon n'a pas pu être ouvert. */
    FAILED,
    DECLINED,
    CANCELLED,
    EXPIRED;

    /** Le défi ne bougera plus : ni en attente de réponse, ni en attente de son salon. */
    public boolean isTerminal() {
        return this != PENDING && this != ACCEPTED;
    }
}
