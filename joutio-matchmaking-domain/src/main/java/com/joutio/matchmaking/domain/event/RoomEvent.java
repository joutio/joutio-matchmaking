package com.joutio.matchmaking.domain.event;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomStatus;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/**
 * Faits de la salle : invitation, présence, préparation de la partie et fin. Ceux qui changent la liste des salles d'un
 * joueur portent ses joueurs humains ({@code roomPlayerIds}) : les consommateurs ne relisent pas la salle.
 */
public sealed interface RoomEvent extends DomainEvent {

    RoomIdentifier roomId();

    /**
     * Salle ouverte : {@code INVITED} pour un défi ou une revanche, sinon {@code WAITING_PLAYERS}, jusqu'à
     * {@code expiresAt}.
     */
    record RoomCreatedEvent(
            RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            @Nullable PlayerIdentifier inviteeId,
            RoomOrigin origin,
            @Nullable BotDifficulty botDifficulty,
            @Nullable GameIdentifier sourceGameId,
            RoomStatus status,
            Instant expiresAt,
            Instant createdAt
    ) implements RoomEvent {
    }

    /** L'invité accepte : la salle attend les deux joueurs jusqu'à {@code expiresAt}. */
    record RoomAcceptedEvent(
            RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            PlayerIdentifier inviteeId,
            RoomOrigin origin,
            Instant expiresAt,
            Instant acceptedAt
    ) implements RoomEvent {
    }

    /** L'invité refuse : la salle se termine. */
    record RoomDeclinedEvent(
            RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            PlayerIdentifier inviteeId,
            RoomOrigin origin,
            Instant declinedAt
    ) implements RoomEvent {
    }

    /**
     * Un joueur entre dans la salle ; le premier venu d'un salon partagé en devient l'invité. {@code player} est son
     * profil, {@code null} pour le bot d'un entraînement, présent dès la création.
     */
    record RoomEnteredEvent(
            RoomIdentifier roomId,
            PlayerIdentifier playerId,
            @Nullable PlayerSnapshot player,
            Set<PlayerIdentifier> roomPlayerIds,
            Instant enteredAt
    ) implements RoomEvent {
    }

    /** Les deux joueurs sont présents : la préparation démarre. */
    record RoomAllPlayersPresentEvent(RoomIdentifier roomId, Instant presentAt) implements RoomEvent {
    }

    /** Les profils sont réunis : la salle cherche les questions déjà jouées. */
    record RoomPlayersLoadedEvent(RoomIdentifier roomId, Instant loadedAt) implements RoomEvent {
    }

    /** Les questions déjà jouées sont connues : la salle tire les questions. */
    record RoomPlayedQuestionsLoadedEvent(
            RoomIdentifier roomId,
            PlayedQuestions playedQuestions,
            Instant loadedAt
    ) implements RoomEvent {
    }

    /** Les questions sont tirées : la salle vérifie le sujet puis crée la partie. */
    record RoomQuestionsLoadedEvent(
            RoomIdentifier roomId,
            DrawnQuestions questions,
            Instant loadedAt
    ) implements RoomEvent {
    }

    /** Le sujet est toujours publié : la saga demande la création de la partie. */
    record RoomTopicAvailableEvent(RoomIdentifier roomId, Instant checkedAt) implements RoomEvent {
    }

    /** Game a créé la partie. */
    record RoomGameCreatedEvent(
            RoomIdentifier roomId,
            GameIdentifier gameId,
            Instant gameCreatedAt
    ) implements RoomEvent {
    }

    /** Le joueur n'est plus présent ; il reste dans la salle. */
    record RoomLeftEvent(
            RoomIdentifier roomId,
            PlayerIdentifier playerId,
            RoomLeaveReason reason,
            Set<PlayerIdentifier> roomPlayerIds,
            Instant leftAt
    ) implements RoomEvent {
    }

    /**
     * {@code playerId} relance {@code targetId} : en invitation, le défi est renvoyé ; en présence, l'absent est appelé
     * (« wizz »). Prochaine relance de ce joueur à {@code remindableAt}.
     */
    record RoomRemindedEvent(
            RoomIdentifier roomId,
            PlayerIdentifier playerId,
            PlayerIdentifier targetId,
            RoomReminderStage stage,
            TopicIdentifier topicId,
            @Nullable GameIdentifier sourceGameId,
            Instant expiresAt,
            Instant remindedAt,
            Instant remindableAt
    ) implements RoomEvent {
    }

    record RoomCancelledEvent(
            RoomIdentifier roomId,
            PlayerIdentifier initiatorId,
            RoomCancelReason reason,
            Set<PlayerIdentifier> roomPlayerIds,
            Instant cancelledAt
    ) implements RoomEvent {
    }

    /** La partie est créée : {@code gameId} mène à l'arène. */
    record RoomCompletedEvent(
            RoomIdentifier roomId,
            GameIdentifier gameId,
            RoomOrigin origin,
            PlayerIdentifier initiatorId,
            Set<PlayerIdentifier> roomPlayerIds,
            Instant completedAt
    ) implements RoomEvent {
    }

    /** La partie n'a pas pu être préparée. */
    record RoomFailedEvent(
            RoomIdentifier roomId,
            RoomFailureReason reason,
            Instant failedAt
    ) implements RoomEvent {
    }

    /** L'échéance de l'étape est passée : invitation sans réponse, ou salle jamais lancée. */
    record RoomExpiredEvent(
            RoomIdentifier roomId,
            Set<PlayerIdentifier> roomPlayerIds,
            Instant expiredAt
    ) implements RoomEvent {
    }

    /** Purge après rétention : l'agrégat est supprimé, la projection supprime sa ligne. */
    record RoomPurgedEvent(RoomIdentifier roomId, Instant purgedAt) implements RoomEvent {
    }
}
