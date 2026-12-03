package com.joutio.matchmaking.infrastructure.out.persistence.mapper;

import com.joutio.matchmaking.domain.model.Room;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomEntity;

public final class RoomEntityMapper {

    private RoomEntityMapper() {
    }

    public static Room toDomain(RoomEntity entity) {
        return Room.builder()
                .roomId(entity.getRoomId())
                .topicId(entity.getTopicId())
                .initiatorId(entity.getInitiatorId())
                .opponentId(entity.getOpponentId())
                .participantId(entity.getParticipantId())
                .gameId(entity.getGameId())
                .vsBot(entity.isVsBot())
                .origin(entity.getOrigin())
                .sourceGameId(entity.getSourceGameId())
                .status(entity.getStatus())
                .initiatorPresent(entity.isInitiatorPresent())
                .participantPresent(entity.isParticipantPresent())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .remindableAt(entity.getRemindableAt())
                .presenceRemindedBy(entity.getPresenceRemindedBy())
                .presenceRemindableAt(entity.getPresenceRemindableAt())
                .failureReason(entity.getFailureReason())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }

    public static RoomEntity toEntity(Room room) {
        RoomEntity entity = new RoomEntity();
        entity.setRoomId(room.roomId());
        entity.setTopicId(room.topicId());
        entity.setInitiatorId(room.initiatorId());
        entity.setOpponentId(room.opponentId());
        entity.setParticipantId(room.participantId());
        entity.setGameId(room.gameId());
        entity.setVsBot(room.vsBot());
        entity.setOrigin(room.origin());
        entity.setSourceGameId(room.sourceGameId());
        entity.setStatus(room.status());
        entity.setVersion(room.version());
        entity.setInitiatorPresent(room.initiatorPresent());
        entity.setParticipantPresent(room.participantPresent());
        entity.setCreatedAt(room.createdAt());
        entity.setExpiresAt(room.expiresAt());
        entity.setRemindableAt(room.remindableAt());
        entity.setPresenceRemindedBy(room.presenceRemindedBy());
        entity.setPresenceRemindableAt(room.presenceRemindableAt());
        entity.setFailureReason(room.failureReason());
        entity.setUpdatedAt(room.updatedAt());
        return entity;
    }
}
