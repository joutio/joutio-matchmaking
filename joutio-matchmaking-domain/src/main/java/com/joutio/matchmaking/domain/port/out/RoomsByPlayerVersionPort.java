package com.joutio.matchmaking.domain.port.out;

/**
 * Port sortant - version de la liste des salles d'un joueur : un compteur par joueur, incrémenté atomiquement à chaque
 * entrée ou sortie d'une salle de sa liste, donc monotone même si plusieurs segments écrivent en même temps.
 */
public interface RoomsByPlayerVersionPort {

    /** Incrémente la version du joueur et renvoie la nouvelle valeur (1 à la première écriture). */
    long increment(String playerId);

    /** Version courante, 0 si aucune salle du joueur n'a encore été écrite. */
    long current(String playerId);
}
