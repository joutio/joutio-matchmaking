package com.joutio.matchmaking.infrastructure.out.persistence.mapper;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCandidate;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingJpaEntity;
import com.joutio.microservice.core.domain.model.i18n.Language;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@link Matchmaking} ↔ ligne {@code matchmaking_entry} ; une ligne du pool en {@link MatchmakingCandidate}. */
public final class MatchmakingJpaEntityMapper {

    private static final String LANGUAGE_SEPARATOR = ",";

    private MatchmakingJpaEntityMapper() {
    }

    public static Matchmaking toDomain(MatchmakingJpaEntity entity) {
        PlayerIdentifier opponentId = null;
        if (entity.getOpponentId() != null) {
            opponentId = new PlayerIdentifier(entity.getOpponentId());
        }
        RoomIdentifier roomId = null;
        if (entity.getRoomId() != null) {
            roomId = new RoomIdentifier(entity.getRoomId());
        }
        return Matchmaking.builder()
                .matchmakingId(new MatchmakingIdentifier(entity.getMatchmakingId()))
                .playerId(new PlayerIdentifier(entity.getPlayerId()))
                .topicId(new TopicIdentifier(entity.getTopicId()))
                .rating(new Rating(entity.getRating()))
                .languages(decodeLanguages(entity.getLanguages()))
                .opponentId(opponentId)
                .roomId(roomId)
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .deadlineAt(entity.getDeadlineAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }

    public static MatchmakingJpaEntity toEntity(Matchmaking matchmaking) {
        MatchmakingJpaEntity entity = new MatchmakingJpaEntity();
        entity.setMatchmakingId(matchmaking.matchmakingId().value());
        entity.setPlayerId(matchmaking.playerId().value());
        entity.setTopicId(matchmaking.topicId().value());
        entity.setRating(matchmaking.rating().value());
        entity.setLanguages(encodeLanguages(matchmaking.languages()));
        if (matchmaking.opponentId() != null) {
            entity.setOpponentId(matchmaking.opponentId().value());
        }
        if (matchmaking.roomId() != null) {
            entity.setRoomId(matchmaking.roomId().value());
        }
        entity.setStatus(matchmaking.status());
        entity.setCreatedAt(matchmaking.createdAt());
        entity.setDeadlineAt(matchmaking.deadlineAt());
        entity.setUpdatedAt(matchmaking.updatedAt());
        entity.setVersion(matchmaking.version());
        return entity;
    }

    public static MatchmakingCandidate toCandidate(MatchmakingJpaEntity entity) {
        return new MatchmakingCandidate(
                new MatchmakingIdentifier(entity.getMatchmakingId()),
                new PlayerIdentifier(entity.getPlayerId()),
                decodeLanguages(entity.getLanguages()),
                entity.getCreatedAt());
    }

    private static String encodeLanguages(Set<Language> languages) {
        List<String> codes = new ArrayList<>();
        for (Language language : languages) {
            codes.add(language.code());
        }
        codes.sort(null);
        return String.join(LANGUAGE_SEPARATOR, codes);
    }

    private static Set<Language> decodeLanguages(String value) {
        Set<Language> languages = new HashSet<>();
        for (String code : value.split(LANGUAGE_SEPARATOR)) {
            if (!code.isBlank()) {
                languages.add(Language.fromCode(code));
            }
        }
        return languages;
    }
}
