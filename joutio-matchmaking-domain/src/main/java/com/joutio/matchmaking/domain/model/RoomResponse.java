package com.joutio.matchmaking.domain.model;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Une salle en ressource ({@link com.joutio.matchmaking.domain.query.RoomQuery.GetRoomQuery}) : rien que ses données,
 * des ids pour le sujet et les joueurs. Émise entière par la projection à chaque changement.
 *
 * @param opponentId    invité nommé d'un défi ou d'une revanche, {@code null} pour un salon partagé
 * @param participantId second joueur entré dans la salle (l'invité, ou le premier venu par le lien)
 * @param expiresAt     échéance de l'étape en cours : réponse à l'invitation, puis attente des joueurs
 * @param remindableAt  prochaine relance possible de l'invitation ({@code INVITED} seulement)
 * @param version       séquence du dernier événement de l'agrégat appliqué
 */
public record RoomResponse(
        String roomId,
        String topicId,
        RoomOrigin origin,
        RoomStatus status,
        boolean vsBot,
        String initiatorId,
        @Nullable String opponentId,
        @Nullable String participantId,
        boolean initiatorPresent,
        boolean participantPresent,
        @Nullable String gameId,
        @Nullable String sourceGameId,
        Instant createdAt,
        Instant expiresAt,
        @Nullable Instant remindableAt,
        long version
) {

    public static RoomResponse of(Room room) {
        return new RoomResponse(room.roomId(), room.topicId(), room.origin(), room.status(), room.vsBot(),
                room.initiatorId(), room.opponentId(), room.participantId(), room.initiatorPresent(),
                room.participantPresent(), room.gameId(), room.sourceGameId(), room.createdAt(), room.expiresAt(),
                room.remindableAt(), room.version());
    }
}
