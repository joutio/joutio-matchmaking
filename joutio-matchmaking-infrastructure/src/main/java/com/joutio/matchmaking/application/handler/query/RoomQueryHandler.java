package com.joutio.matchmaking.application.handler.query;

import com.joutio.matchmaking.application.service.RoomsByPlayerService;
import com.joutio.matchmaking.domain.exception.RoomExceptions;
import com.joutio.matchmaking.domain.model.RoomResponse;
import com.joutio.matchmaking.domain.model.RoomsByPlayerResponse;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.port.out.RoomEventStorePort;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RoomQueryHandler {

    private final RoomRepositoryPort roomRepositoryPort;
    private final RoomEventStorePort roomEventStorePort;
    private final RoomsByPlayerService roomsByPlayer;

    public RoomQueryHandler(RoomRepositoryPort roomRepositoryPort,
                            RoomEventStorePort roomEventStorePort,
                            RoomsByPlayerService roomsByPlayer) {
        this.roomRepositoryPort = roomRepositoryPort;
        this.roomEventStorePort = roomEventStorePort;
        this.roomsByPlayer = roomsByPlayer;
    }

    @QueryHandler
    public Room handle(RoomQuery.GetRoomById query) {
        return roomRepositoryPort.findById(query.roomId())
                .orElseThrow(() -> new RoomExceptions.RoomNotFoundProblem(query.roomId()));
    }

    @QueryHandler
    public List<Room> handle(RoomQuery.GetMyOpenRooms query) {
        return roomRepositoryPort.findActiveByPlayerId(query.playerId());
    }

    /** La salle en ressource, {@code null} si elle n'existe pas (ou plus) ; ses événements viennent de la projection. */
    @QueryHandler
    public RoomResponse handle(RoomQuery.GetRoomQuery query) {
        return roomRepositoryPort.findById(query.roomId()).map(RoomResponse::of).orElse(null);
    }

    @QueryHandler
    public RoomsByPlayerResponse handle(RoomQuery.GetRoomsByPlayerQuery query) {
        return roomsByPlayer.read(query.playerId());
    }

    @QueryHandler
    public List<EventEnvelope> handle(RoomQuery.GetRoomEventsQuery query) {
        return roomEventStorePort.findEventEnvelopesByRoomId(query.roomId());
    }
}
