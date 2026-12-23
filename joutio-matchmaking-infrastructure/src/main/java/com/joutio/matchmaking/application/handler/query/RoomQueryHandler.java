package com.joutio.matchmaking.application.handler.query;

import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import org.axonframework.queryhandling.QueryHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;

/** Lectures des salles, telles que la projection les tient. */
@Component
public class RoomQueryHandler {

    private final RoomRepositoryPort rooms;

    public RoomQueryHandler(RoomRepositoryPort rooms) {
        this.rooms = rooms;
    }

    /** {@code null} tant que la projection n'a pas écrit la salle, ou après sa purge. */
    @QueryHandler
    public @Nullable Room handle(RoomQuery.GetRoomQuery query) {
        return rooms.findById(query.roomId()).orElse(null);
    }

    @QueryHandler
    public List<Room> handle(RoomQuery.GetRoomsByPlayerQuery query) {
        return rooms.findActiveByPlayer(query.playerId());
    }

    /** Veille : aucune valeur initiale, seuls les changements suivants sont poussés. */
    @QueryHandler
    public @Nullable Room handle(RoomQuery.WatchRoomsQuery query) {
        return null;
    }
}
