package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoomProjectionTest {

    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");
    private static final RoomIdentifier ROOM = new RoomIdentifier("room-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final RoomEvent.RoomCreatedEvent CREATED = new RoomEvent.RoomCreatedEvent(ROOM,
            new TopicIdentifier("topic-1"), ALICE, null, RoomOrigin.SHARED, null, null, RoomStatus.WAITING_PLAYERS,
            NOW.plus(RoomRules.WAITING_EXPIRY), NOW);

    private final RoomRepositoryPort rooms = Mockito.mock(RoomRepositoryPort.class);
    private final QueryUpdateEmitter emitter = Mockito.mock(QueryUpdateEmitter.class);
    private final RoomProjection projection = new RoomProjection(rooms, emitter);

    @Test
    void aCreatedRoom_isSaved_andItsEventPushed() {
        projection.on(CREATED, 0, NOW);

        verify(rooms).save(Room.created(CREATED, 0));
        ArgumentCaptor<EventEnvelope> envelope = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(emitter).emit(eq(RoomQuery.GetRoomQuery.class), any(), envelope.capture());
        assertThat(envelope.getValue().payload()).isEqualTo(CREATED);
    }

    @Test
    void aLaterEvent_appliesToTheServedRoom() {
        RoomEvent.RoomEnteredEvent entered = new RoomEvent.RoomEnteredEvent(ROOM, ALICE, null, Set.of(ALICE), NOW);
        Room room = Room.created(CREATED, 0);
        when(rooms.findById(ROOM)).thenReturn(Optional.of(room));

        projection.on(entered, 1, NOW);

        verify(rooms).save(room.apply(entered, 1));
    }

    @Test
    void aPurge_deletesTheRoom() {
        projection.on(new RoomEvent.RoomPurgedEvent(ROOM, NOW), 5, NOW);

        verify(rooms).deleteById(ROOM);
    }
}
