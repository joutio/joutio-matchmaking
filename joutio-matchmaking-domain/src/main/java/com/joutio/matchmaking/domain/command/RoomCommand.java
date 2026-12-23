package com.joutio.matchmaking.domain.command;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomLeaveReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/**
 * Commandes de la salle : salon partagé par lien, entraînement contre le bot, salon d'un défi accepté, ou appariement.
 * Aucune ne porte d'instant : le handler le fixe. Celles d'un joueur ne portent que son intention, les faits qui les
 * jugent sont lus côté commande.
 */
public sealed interface RoomCommand {

    RoomIdentifier roomId();

    /**
     * Le joueur ouvre un salon partagé par lien sur un sujet : le premier qui entre devient son adversaire.
     * L'identifiant est préparé par l'appelant.
     */
    @Command
    record CreateSharedRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId
    ) implements RoomCommand {
    }

    /** Le joueur s'entraîne contre le bot, présent dès la création ; sans niveau, {@code NORMAL}. */
    @Command
    record CreateBotRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            @Nullable BotDifficulty botDifficulty
    ) implements RoomCommand {
    }

    /**
     * Le salon d'un défi accepté ({@code ChallengeRoomSaga}) : le lanceur et l'adversaire, sur le sujet du défi ;
     * {@code sourceGameId} : partie d'origine d'une revanche. Le défi a été jugé à son envoi.
     */
    @Command
    record CreateChallengeRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            @Nullable GameIdentifier sourceGameId
    ) implements RoomCommand {
    }

    /** Le salon de deux joueurs appariés ({@code MatchmakingSaga}), chacun ayant consenti en cherchant. */
    @Command
    record CreateMatchedRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            TopicIdentifier topicId,
            PlayerIdentifier initiatorId,
            PlayerIdentifier inviteeId
    ) implements RoomCommand {
    }

    /**
     * Le joueur entre dans la salle, constaté par le BFF ; le second humain d'un salon partagé y devient invité. Son
     * instantané (pseudonyme, langue, XP du sujet, Elo) est lu côté commande.
     */
    @Command
    record EnterRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId
    ) implements RoomCommand {
    }

    /** Le joueur n'est plus présent, constaté par le serveur ; il reste dans la salle et peut revenir. */
    @Command
    record LeaveRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            RoomLeaveReason reason
    ) implements RoomCommand {
    }

    /** Un joueur présent appelle l'autre, absent (« wizz »). */
    @Command
    record RemindRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId
    ) implements RoomCommand {
    }

    /** Annule la salle au nom de son initiateur, tant qu'elle n'est pas terminée. */
    @Command
    record CancelRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayerIdentifier playerId,
            RoomCancelReason reason
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les profils des joueurs, portés par leurs entrées, sont réunis. */
    @Command
    record MarkRoomPlayersLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les questions déjà jouées par les joueurs sont connues. */
    @Command
    record MarkRoomPlayedQuestionsLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            PlayedQuestions playedQuestions
    ) implements RoomCommand {
    }

    /** Préparation (saga) : les questions sont tirées. */
    @Command
    record MarkRoomQuestionsLoadedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            DrawnQuestions questions
    ) implements RoomCommand {
    }

    /** Préparation (saga) : le sujet est toujours publié, la partie peut être créée. */
    @Command
    record MarkRoomTopicAvailableCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId
    ) implements RoomCommand {
    }

    /** Préparation (saga) : game a accusé la création de la partie. */
    @Command
    record MarkRoomGameCreatedCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            GameIdentifier gameId
    ) implements RoomCommand {
    }

    /** Préparation (saga) : la partie est créée, la salle se termine et reste lisible jusqu'à sa purge. */
    @Command
    record CompleteRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            GameIdentifier gameId
    ) implements RoomCommand {
    }

    /** Préparation (saga, balayeur) : la partie n'a pas pu être préparée. */
    @Command
    record FailRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId,
            RoomFailureReason reason
    ) implements RoomCommand {
    }

    /** Saga, balayeur : l'échéance est passée ; sans effet avant. */
    @Command
    record ExpireRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId
    ) implements RoomCommand {
    }

    /** Saga, balayeur : purge d'une salle terminée, après sa rétention. */
    @Command
    record PurgeRoomCommand(
            @TargetAggregateIdentifier RoomIdentifier roomId
    ) implements RoomCommand {
    }
}
