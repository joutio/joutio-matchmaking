package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomExceptions;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoomProjectionTest {

    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final RoomRepositoryPort rooms = mock(RoomRepositoryPort.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final RoomProjection projection = new RoomProjection(rooms, emitter);

    @Test
    void a_created_room_is_saved_at_the_event_sequence_and_its_event_emitted() {
        RoomEvent.RoomCreatedEvent created = new RoomEvent.RoomCreatedEvent("r1", "t1", "alice", "bob", false, null,
                RoomOrigin.CHALLENGE, null, RoomStatus.INVITED, AT.plusSeconds(3600), AT);

        projection.on(created, 0, AT);

        assertThat(saved()).extracting(Room::version, Room::status).containsExactly(0L, RoomStatus.INVITED);
        EventEnvelope envelope = emitted();
        assertThat(envelope.sequenceNumber()).isZero();
        assertThat(envelope.payload()).isEqualTo(created);
    }

    @Test
    void an_event_applies_to_the_stored_room() {
        when(rooms.findById("r1")).thenReturn(Optional.of(invited()));

        projection.on(new RoomEvent.RoomAcceptedEvent("r1", "t1", "alice", "bob", RoomOrigin.CHALLENGE,
                AT.plusSeconds(600), AT), 1, AT);

        Room saved = saved();
        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.status()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(emitted().sequenceNumber()).isEqualTo(1);
    }

    @Test
    void a_purge_deletes_the_room_and_is_emitted() {
        projection.on(new RoomEvent.RoomPurgedEvent("r1", AT), 9, AT);

        verify(rooms).deleteById("r1");
        verify(rooms, never()).save(any());
        assertThat(emitted().sequenceNumber()).isEqualTo(9);
    }

    @Test
    void an_event_for_an_unknown_room_fails() {
        when(rooms.findById("r1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projection.on(new RoomEvent.RoomFailedEvent("r1", "x", AT), 3, AT))
                .isInstanceOf(RoomExceptions.RoomNotFoundProblem.class);
    }

    private Room saved() {
        ArgumentCaptor<Room> captor = ArgumentCaptor.forClass(Room.class);
        verify(rooms).save(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private EventEnvelope emitted() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(emitter).emit(eq(GetRoomQuery.class), any(Predicate.class), captor.capture());
        return (EventEnvelope) captor.getValue();
    }

    private static Room invited() {
        return Room.builder().roomId("r1").topicId("t1").initiatorId("alice").opponentId("bob")
                .origin(RoomOrigin.CHALLENGE).status(RoomStatus.INVITED).createdAt(AT).expiresAt(AT.plusSeconds(60))
                .updatedAt(AT).build();
    }
}
