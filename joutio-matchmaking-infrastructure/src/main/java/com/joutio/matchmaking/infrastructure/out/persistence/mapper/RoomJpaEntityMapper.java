package com.joutio.matchmaking.infrastructure.out.persistence.mapper;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import com.joutio.matchmaking.domain.query.RoomParticipant;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.RoomParticipantJpaEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** {@link Room} ↔ lignes {@code room_entry} et {@code room_participant}. */
public final class RoomJpaEntityMapper {

    private RoomJpaEntityMapper() {
    }

    public static Room toDomain(RoomJpaEntity entity) {
        List<RoomParticipant> participants = new ArrayList<>();
        for (RoomParticipantJpaEntity participant : entity.getParticipants()) {
            participants.add(new RoomParticipant(
                    new PlayerIdentifier(participant.getPlayerId()),
                    participant.getRole(),
                    participant.isPresent(),
                    participant.getRemindableAt()));
        }
        return Room.builder()
                .roomId(new RoomIdentifier(entity.getRoomId()))
                .topicId(new TopicIdentifier(entity.getTopicId()))
                .origin(entity.getOrigin())
                .botDifficulty(entity.getBotDifficulty())
                .sourceGameId(nullableGame(entity.getSourceGameId()))
                .status(entity.getStatus())
                .participants(participants)
                .gameId(nullableGame(entity.getGameId()))
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .remindableAt(entity.getRemindableAt())
                .failureReason(entity.getFailureReason())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }

    public static RoomJpaEntity toEntity(Room room) {
        RoomJpaEntity entity = new RoomJpaEntity();
        entity.setRoomId(room.roomId().value());
        entity.setTopicId(room.topicId().value());
        entity.setOrigin(room.origin());
        entity.setBotDifficulty(room.botDifficulty());
        entity.setSourceGameId(nullableValue(room.sourceGameId()));
        entity.setStatus(room.status());
        entity.setGameId(nullableValue(room.gameId()));
        entity.setCreatedAt(room.createdAt());
        entity.setExpiresAt(room.expiresAt());
        entity.setRemindableAt(room.remindableAt());
        entity.setFailureReason(room.failureReason());
        entity.setUpdatedAt(room.updatedAt());
        entity.setVersion(room.version());
        int position = 0;
        for (RoomParticipant participant : room.participants()) {
            RoomParticipantJpaEntity row = new RoomParticipantJpaEntity();
            row.setId(room.roomId().value() + ":" + participant.playerId().value());
            row.setRoom(entity);
            row.setPlayerId(participant.playerId().value());
            row.setPosition(position);
            row.setRole(participant.role());
            row.setPresent(participant.present());
            row.setRemindableAt(participant.remindableAt());
            entity.getParticipants().add(row);
            position++;
        }
        return entity;
    }

    private static @Nullable GameIdentifier nullableGame(@Nullable String gameId) {
        if (gameId == null) {
            return null;
        }
        return new GameIdentifier(gameId);
    }

    private static @Nullable String nullableValue(@Nullable GameIdentifier gameId) {
        if (gameId == null) {
            return null;
        }
        return gameId.value();
    }
}
