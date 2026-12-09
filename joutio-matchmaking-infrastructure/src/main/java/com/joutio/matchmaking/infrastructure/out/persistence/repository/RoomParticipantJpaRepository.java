package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomParticipantJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface RoomParticipantJpaRepository extends JpaRepository<RoomParticipantJpaEntity, String> {

    List<RoomParticipantJpaEntity> findByPlayerIdAndRoomStatusInOrderByRoomCreatedAtDesc(String playerId,
                                                                                         Collection<RoomStatus> statuses);

    List<RoomParticipantJpaEntity> findByPlayerIdAndPresentTrueAndRoomStatus(String playerId, RoomStatus status);
}
