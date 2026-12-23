package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery;
import com.joutio.matchmaking.domain.query.RoomQuery.WatchRoomsQuery;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * Les salles servies : chaque {@link RoomEvent} s'applique à la salle ({@link Room#apply}), qui est enregistrée
 * (supprimée à sa purge), puis la salle entière est poussée au commit aux abonnés de {@link GetRoomQuery} et à ceux de
 * {@link WatchRoomsQuery} de ses participants. Une purge ne pousse rien : l'état terminal reste affiché.
 */
@Component
@ProcessingGroup("room-projection")
public class RoomProjection {

    private final RoomRepositoryPort rooms;
    private final QueryUpdateEmitter emitter;

    public RoomProjection(RoomRepositoryPort rooms, QueryUpdateEmitter emitter) {
        this.rooms = rooms;
        this.emitter = emitter;
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomCreatedEvent event, @SequenceNumber long sequence) {
        save(Room.created(event, sequence));
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomPurgedEvent event) {
        rooms.deleteById(event.roomId());
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent event, @SequenceNumber long sequence) {
        Room room = rooms.findById(event.roomId())
                .orElseThrow(() -> new RoomProblems.RoomNotFoundProblem(event.roomId()));
        save(room.apply(event, sequence));
    }

    private void save(Room room) {
        rooms.save(room);
        emitter.emit(GetRoomQuery.class, query -> query.roomId().equals(room.roomId()), room);
        emitter.emit(WatchRoomsQuery.class, query -> room.includes(query.playerId()), room);
    }
}
