package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomResponse;
import com.joutio.matchmaking.domain.model.RoomsByPlayerEventResponse;
import com.joutio.matchmaking.domain.model.RoomsByPlayerResponse;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.port.out.RoomsByPlayerVersionPort;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomsByPlayerQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Liste des salles non terminales d'un joueur en ressource ({@link GetRoomsByPlayerQuery}) : lecture, et émission de
 * chaque entrée ou sortie d'une salle, versionnée par le compteur de la liste du joueur.
 *
 * <p>Appelé par la projection, dans sa transaction : le compteur est incrémenté sous verrou de ligne, et l'émission
 * part au commit de l'unité de travail. Les changements d'une salle déjà listée passent par sa propre ressource.</p>
 */
@Service
public class RoomsByPlayerService {

    private final RoomRepositoryPort rooms;
    private final RoomsByPlayerVersionPort versions;
    private final QueryUpdateEmitter emitter;

    public RoomsByPlayerService(RoomRepositoryPort rooms, RoomsByPlayerVersionPort versions,
                                QueryUpdateEmitter emitter) {
        this.rooms = rooms;
        this.versions = versions;
        this.emitter = emitter;
    }

    public RoomsByPlayerResponse read(String playerId) {
        return new RoomsByPlayerResponse(playerId,
                rooms.findActiveByPlayerId(playerId).stream().map(RoomResponse::of).toList(),
                versions.current(playerId));
    }

    /** La salle entre dans la liste de ces joueurs. */
    public void added(Collection<String> playerIds, Room room, Instant at) {
        humans(playerIds).forEach(playerId ->
                emit(playerId, at, new RoomsByPlayerEventResponse.Added(RoomResponse.of(room))));
    }

    /** La salle sort de la liste de ces joueurs. */
    public void removed(Collection<String> playerIds, String roomId, Instant at) {
        humans(playerIds).forEach(playerId -> emit(playerId, at, new RoomsByPlayerEventResponse.Removed(roomId)));
    }

    private void emit(String playerId, Instant at, RoomsByPlayerEventResponse event) {
        long version = versions.increment(playerId);
        emitter.emit(GetRoomsByPlayerQuery.class, query -> query.playerId().equals(playerId),
                EventEnvelope.of(playerId, version, at, event));
    }

    private static Stream<String> humans(Collection<String> playerIds) {
        return playerIds.stream()
                .filter(Objects::nonNull)
                .filter(playerId -> !JoutioConstants.SYSTEM_USER_ID.equals(playerId))
                .distinct();
    }
}
