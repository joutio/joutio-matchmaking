package com.joutio.matchmaking.domain.command;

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
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Commandes de la salle : défi ou revanche (invité nommé qui accepte), salon partagé par lien, appariement, ou
 * entraînement contre le bot. Chacune porte son instant.
 */
public sealed interface RoomCommand {

    RoomIdentifier roomId();

    /**
     * Ouvre une salle ; le créateur en est l'initiateur. L'origine décide du second joueur ({@link RoomOrigin}) : défi,
     * revanche et appariement nomment l'invité, un entraînement nomme le bot et son niveau, un salon partagé n'en nomme
     * pas. {@code sourceGameId} : partie terminée d'origine d'une revanche.
     */
    @Command
    record CreateRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            @Nullable PlayerIdentifier inviteeId,
            RoomOrigin origin,
            @Nullable BotDifficulty botDifficulty,
            @Nullable GameIdentifier sourceGameId,
            Instant createdAt
    ) implements RoomCommand {
    }

    /** L'invité accepte le défi : la salle attend les deux joueurs. */
    @Command
    record AcceptRoomInvitationCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            Instant acceptedAt
    ) implements RoomCommand {
    }

    /** L'invité refuse le défi : la salle se termine. */
    @Command
    record DeclineRoomInvitationCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            Instant declinedAt
    ) implements RoomCommand {
    }

    /**
     * Le joueur entre dans la salle, constaté par le BFF ; le second humain d'un salon partagé y devient invité.
     * {@code player} : son profil, préparé par le BFF.
     */
    @Command
    record EnterRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            PlayerSnapshot player,
            Instant enteredAt
    ) implements RoomCommand {
    }

    /** Le joueur n'est plus présent, constaté par le serveur ; il reste dans la salle et peut revenir. */
    @Command
    record LeaveRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            RoomLeaveReason reason,
            Instant leftAt
    ) implements RoomCommand {
    }

    /**
     * Relance, selon l'étape : en invitation, le lanceur renvoie son défi ; en attente des joueurs, un joueur présent
     * appelle l'autre, absent.
     */
    @Command
    record RemindRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            Instant remindedAt
    ) implements RoomCommand {
    }

    /** Annule la salle au nom de son initiateur, tant qu'elle n'est pas terminée. */
    @Command
    record CancelRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            RoomCancelReason reason,
            Instant cancelledAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les profils des joueurs, portés par leurs entrées, sont réunis. */
    @Command
    record MarkRoomPlayersLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            Instant loadedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les questions déjà jouées par les joueurs sont connues. */
    @Command
    record MarkRoomPlayedQuestionsLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayedQuestions playedQuestions,
            Instant loadedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les questions sont tirées. */
    @Command
    record MarkRoomQuestionsLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            DrawnQuestions questions,
            Instant loadedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : le sujet est toujours publié, la partie peut être créée. */
    @Command
    record MarkRoomTopicAvailableCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            Instant checkedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : game a accusé la création de la partie. */
    @Command
    record MarkRoomGameCreatedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            GameIdentifier gameId,
            Instant gameCreatedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga) : la partie est créée, la salle se termine et reste lisible jusqu'à sa purge. */
    @Command
    record CompleteRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            GameIdentifier gameId,
            Instant completedAt
    ) implements RoomCommand {
    }

    /** Préparation (saga, balayeur) : la partie n'a pas pu être préparée. */
    @Command
    record FailRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            RoomFailureReason reason,
            Instant failedAt
    ) implements RoomCommand {
    }

    /** Saga, balayeur : l'échéance de l'étape en cours est passée. */
    @Command
    record ExpireRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            Instant expiredAt
    ) implements RoomCommand {
    }

    /** Saga, balayeur : purge d'une salle terminée, après sa rétention. */
    @Command
    record PurgeRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            Instant purgedAt
    ) implements RoomCommand {
    }
}
