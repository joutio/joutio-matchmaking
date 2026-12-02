package com.joutio.matchmaking.application.service;

import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomResponse;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.RoomsByPlayerEventResponse;
import com.joutio.matchmaking.domain.model.RoomsByPlayerResponse;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.port.out.RoomsByPlayerVersionPort;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomsByPlayerQuery;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.event.EventEnvelope;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoomsByPlayerServiceTest {

    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final RoomRepositoryPort rooms = mock(RoomRepositoryPort.class);
    private final RoomsByPlayerVersionPort versions = mock(RoomsByPlayerVersionPort.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final RoomsByPlayerService service = new RoomsByPlayerService(rooms, versions, emitter);

    private final Room room = Room.builder().roomId("r1").topicId("t1").initiatorId("alice").opponentId("bob")
            .origin(RoomOrigin.CHALLENGE).status(RoomStatus.INVITED).createdAt(AT).expiresAt(AT).updatedAt(AT)
            .version(2).build();

    @Test
    void reads_the_active_rooms_of_the_player_with_the_list_version() {
        when(rooms.findActiveByPlayerId("alice")).thenReturn(List.of(room));
        when(versions.current("alice")).thenReturn(7L);

        assertThat(service.read("alice")).isEqualTo(new RoomsByPlayerResponse("alice", List.of(RoomResponse.of(room)), 7));
    }

    @Test
    void emits_each_entry_to_the_humans_only_at_their_next_list_version() {
        when(versions.increment("alice")).thenReturn(8L);

        service.added(Arrays.asList("alice", JoutioConstants.SYSTEM_USER_ID, null), room, AT);

        verify(emitter).emit(eq(GetRoomsByPlayerQuery.class), any(),
                eq(EventEnvelope.of("alice", 8, AT, new RoomsByPlayerEventResponse.Added(RoomResponse.of(room)))));
        verify(versions, never()).increment(JoutioConstants.SYSTEM_USER_ID);
    }

    @Test
    void emits_a_removal() {
        when(versions.increment("bob")).thenReturn(3L);

        service.removed(List.of("bob"), "r1", AT);

        verify(emitter).emit(eq(GetRoomsByPlayerQuery.class), any(),
                eq(EventEnvelope.of("bob", 3, AT, new RoomsByPlayerEventResponse.Removed("r1"))));
    }
}
