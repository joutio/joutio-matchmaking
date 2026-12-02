package com.joutio.matchmaking.domain.model;

import java.util.List;

/**
 * Salles non terminales d'un joueur ({@link com.joutio.matchmaking.domain.query.RoomQuery.GetRoomsByPlayerQuery}) :
 * défis reçus et envoyés, salles en attente, préparation en cours. Tenue à jour par les
 * {@link RoomsByPlayerEventResponse} (une salle entre, une salle sort) ; chaque salle suit ensuite sa propre ressource.
 *
 * @param version compteur de la liste du joueur
 */
public record RoomsByPlayerResponse(String playerId, List<RoomResponse> rooms, long version) {
}
