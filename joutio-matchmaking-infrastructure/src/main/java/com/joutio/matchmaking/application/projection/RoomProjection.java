package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomExceptions;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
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
 * Read model des salles : chaque {@link RoomEvent} s'applique à la salle ({@link Room#apply}), qui est enregistrée
 * (supprimée à sa purge), puis l'événement est émis aux abonnés de {@link GetRoomQuery} au commit, versionné par sa
 * séquence. Les états terminaux sont conservés le temps de la rétention.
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
    public void on(RoomEvent event, @SequenceNumber long sequence, @Timestamp Instant at) {
        if (event instanceof RoomEvent.RoomPurgedEvent) {
            rooms.deleteById(event.roomId());
        } else {
            rooms.save(event instanceof RoomEvent.RoomCreatedEvent created
                    ? Room.created(created, sequence)
                    : rooms.findById(event.roomId())
                            .orElseThrow(() -> new RoomExceptions.RoomNotFoundProblem(event.roomId()))
                            .apply(event, sequence));
        }
        emitter.emit(GetRoomQuery.class, query -> query.roomId().equals(event.roomId()),
                EventEnvelope.of(event.roomId(), sequence, at, event));
    }
}
