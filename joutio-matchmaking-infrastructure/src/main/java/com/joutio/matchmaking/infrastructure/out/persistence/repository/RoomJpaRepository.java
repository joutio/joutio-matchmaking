package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface RoomJpaRepository extends JpaRepository<RoomJpaEntity, String> {

    List<RoomJpaEntity> findByStatusInAndExpiresAtBefore(Collection<RoomStatus> statuses, Instant before);

    List<RoomJpaEntity> findByStatusInAndUpdatedAtBefore(Collection<RoomStatus> statuses, Instant before);
}
