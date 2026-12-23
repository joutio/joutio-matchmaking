package com.joutio.matchmaking.infrastructure.out.persistence.adapter;

import com.joutio.matchmaking.application.port.out.RoomRepositoryPort;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomParticipantJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.mapper.RoomJpaEntityMapper;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.RoomJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.RoomParticipantJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

@Component
@SecondaryAdapter
public class RoomRepositoryAdapter implements RoomRepositoryPort {

    private static final Set<RoomStatus> OPEN = statuses(RoomStatus::isOpen);
    private static final Set<RoomStatus> TERMINAL = statuses(RoomStatus::isTerminal);
    private static final Set<RoomStatus> NOT_TERMINAL = statuses(status -> !status.isTerminal());
    private static final Set<RoomStatus> PREPARING = statuses(status -> !status.isOpen() && !status.isTerminal());

    private final RoomJpaRepository rooms;
    private final RoomParticipantJpaRepository participants;

    public RoomRepositoryAdapter(RoomJpaRepository rooms, RoomParticipantJpaRepository participants) {
        this.rooms = rooms;
        this.participants = participants;
    }

    @Override
    @Transactional
    public void save(Room room) {
        rooms.save(RoomJpaEntityMapper.toEntity(room));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Room> findById(RoomIdentifier roomId) {
        return rooms.findById(roomId.value()).map(RoomJpaEntityMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Room> findActiveByPlayer(PlayerIdentifier playerId) {
        return roomsOf(participants.findByPlayerIdAndRoomStatusInOrderByRoomCreatedAtDesc(
                playerId.value(),
                NOT_TERMINAL));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Room> findOpenBetween(PlayerIdentifier playerId, PlayerIdentifier otherPlayerId) {
        List<Room> between = new ArrayList<>();
        for (Room room : roomsOf(participants.findByPlayerIdAndRoomStatusInOrderByRoomCreatedAtDesc(
                playerId.value(),
                OPEN))) {
            if (room.includes(otherPlayerId)) {
                between.add(room);
            }
        }
        return between;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Room> findWaitingWherePresent(PlayerIdentifier playerId) {
        return roomsOf(participants.findByPlayerIdAndPresentTrueAndRoomStatus(
                playerId.value(),
                RoomStatus.WAITING_PLAYERS));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomIdentifier> findOpenExpiredBefore(Instant before) {
        return idsOf(rooms.findByStatusInAndExpiresAtBefore(OPEN, before));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomIdentifier> findPreparingUpdatedBefore(Instant before) {
        return idsOf(rooms.findByStatusInAndUpdatedAtBefore(PREPARING, before));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoomIdentifier> findTerminalUpdatedBefore(Instant before) {
        return idsOf(rooms.findByStatusInAndUpdatedAtBefore(TERMINAL, before));
    }

    @Override
    @Transactional
    public void deleteById(RoomIdentifier roomId) {
        rooms.deleteById(roomId.value());
    }

    private static List<Room> roomsOf(List<RoomParticipantJpaEntity> rows) {
        List<Room> found = new ArrayList<>();
        for (RoomParticipantJpaEntity row : rows) {
            found.add(RoomJpaEntityMapper.toDomain(row.getRoom()));
        }
        return found;
    }

    private static List<RoomIdentifier> idsOf(List<RoomJpaEntity> rows) {
        List<RoomIdentifier> ids = new ArrayList<>();
        for (RoomJpaEntity row : rows) {
            ids.add(new RoomIdentifier(row.getRoomId()));
        }
        return ids;
    }

    private static Set<RoomStatus> statuses(Predicate<RoomStatus> kept) {
        Set<RoomStatus> statuses = EnumSet.noneOf(RoomStatus.class);
        for (RoomStatus status : RoomStatus.values()) {
            if (kept.test(status)) {
                statuses.add(status);
            }
        }
        return statuses;
    }
}
