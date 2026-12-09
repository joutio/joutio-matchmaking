package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Les salles servies : chaque {@link RoomEvent} s'applique à la salle ({@link Room#apply}), qui est enregistrée
 * (supprimée à sa purge), puis l'événement est poussé aux abonnés de {@link GetRoomQuery} au commit, versionné par sa
 * séquence.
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
    public void on(RoomEvent.RoomCreatedEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        rooms.save(Room.created(event, sequence));
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomPurgedEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        rooms.deleteById(event.roomId());
        emit(event, sequence, at);
    }

    @EventHandler
    @Transactional
    public void on(RoomEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        Room room = rooms.findById(event.roomId())
                .orElseThrow(() -> new RoomProblems.RoomNotFoundProblem(event.roomId()));
        rooms.save(room.apply(event, sequence));
        emit(event, sequence, at);
    }

    private void emit(RoomEvent event, long sequence, Instant at) {
        EventEnvelope envelope = EventEnvelope.of(event.roomId().value(), sequence, at, event);
        emitter.emit(GetRoomQuery.class, query -> query.roomId().equals(event.roomId()), envelope);
    }
}
