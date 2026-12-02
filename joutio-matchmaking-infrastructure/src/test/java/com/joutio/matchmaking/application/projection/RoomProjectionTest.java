package com.joutio.matchmaking.application.projection;

import com.joutio.matchmaking.application.service.RoomsByPlayerService;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomResponse;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery;
import org.axonframework.queryhandling.QueryUpdateEmitter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RoomProjectionTest {

    private static final Instant AT = Instant.parse("2026-11-26T10:00:00Z");

    private final RoomRepositoryPort rooms = mock(RoomRepositoryPort.class);
    private final RoomsByPlayerService roomsByPlayer = mock(RoomsByPlayerService.class);
    private final QueryUpdateEmitter emitter = mock(QueryUpdateEmitter.class);
    private final RoomProjection projection = new RoomProjection(rooms, roomsByPlayer, emitter);

    @Test
    void a_challenge_enters_the_lists_of_both_players_at_the_event_sequence() {
        projection.on(new RoomEvent.RoomCreatedEvent("r1", "t1", "alice", "bob", false, null, RoomOrigin.CHALLENGE,
                null, RoomStatus.INVITED, AT.plusSeconds(3600), AT), 0);

        Room saved = saved();
        assertThat(saved.version()).isZero();
        assertThat(saved.status()).isEqualTo(RoomStatus.INVITED);
        verify(roomsByPlayer).added(Arrays.asList("alice", "bob"), saved, AT);
    }

    @Test
    void an_acceptance_is_saved_and_emitted_to_the_room_subscribers() {
        when(rooms.findById("r1")).thenReturn(Optional.of(invited()));

        projection.on(new RoomEvent.RoomAcceptedEvent("r1", "t1", "alice", "bob", RoomOrigin.CHALLENGE,
                AT.plusSeconds(600), AT), 1);

        Room saved = saved();
        assertThat(saved.version()).isEqualTo(1);
        assertThat(saved.expiresAt()).isEqualTo(AT.plusSeconds(600));
        verify(emitter).emit(eq(GetRoomQuery.class), any(), eq(RoomResponse.of(saved)));
        verifyNoInteractions(roomsByPlayer);
    }

    @Test
    void the_first_player_coming_by_the_link_gets_the_room_in_his_list() {
        Room shared = invited().toBuilder().opponentId(null).origin(RoomOrigin.SHARED)
                .status(RoomStatus.WAITING_PLAYERS).build();
        when(rooms.findById("r1")).thenReturn(Optional.of(shared));

        projection.on(new RoomEvent.RoomEnteredEvent("r1", "carol", null, AT, "p1", Set.of("alice", "carol")), 2);

        Room saved = saved();
        assertThat(saved.participantId()).isEqualTo("carol");
        verify(emitter).emit(eq(GetRoomQuery.class), any(), eq(RoomResponse.of(saved)));
        verify(roomsByPlayer).added(List.of("carol"), saved, AT);
    }

    @Test
    void a_terminal_room_leaves_the_lists_of_its_players() {
        when(rooms.findById("r1")).thenReturn(Optional.of(invited()));

        projection.on(new RoomEvent.RoomDeclinedEvent("r1", "t1", "alice", "bob", RoomOrigin.CHALLENGE, AT), 3);

        assertThat(saved().status()).isEqualTo(RoomStatus.DECLINED);
        verify(roomsByPlayer).removed(Arrays.asList("alice", "bob", null), "r1", AT);
    }

    @Test
    void an_internal_step_only_moves_the_version() {
        when(rooms.findById("r1")).thenReturn(Optional.of(invited()));

        projection.on(new RoomEvent.RoomTopicAvailabilityConfirmedEvent("r1", AT), 4);

        assertThat(saved().version()).isEqualTo(4);
        verify(emitter, never()).emit(any(Class.class), any(), any());
    }

    private Room saved() {
        ArgumentCaptor<Room> captor = ArgumentCaptor.forClass(Room.class);
        verify(rooms).save(captor.capture());
        return captor.getValue();
    }

    private static Room invited() {
        return Room.builder().roomId("r1").topicId("t1").initiatorId("alice").opponentId("bob")
                .origin(RoomOrigin.CHALLENGE).status(RoomStatus.INVITED).createdAt(AT).expiresAt(AT.plusSeconds(60))
                .updatedAt(AT).build();
    }
}
