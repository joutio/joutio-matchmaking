package com.joutio.matchmaking.domain.command;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeCancelReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;
import org.jspecify.annotations.Nullable;

/**
 * Commandes d'un défi nominatif ou d'une revanche : seulement l'intention du joueur, sans instant (le handler le fixe).
 * Les faits qui la jugent (compte et profil de l'adversaire, sujet, blocages, partie d'origine, défis en attente, plan)
 * sont lus côté commande.
 */
public sealed interface ChallengeCommand {

    ChallengeIdentifier challengeId();

    /**
     * Lance un défi, ou une revanche si {@code sourceGameId} nomme la partie terminée d'où il part. L'identifiant est
     * préparé par l'appelant.
     */
    @Command
    record IssueChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            PlayerIdentifier challengerId,
            PlayerIdentifier opponentId,
            TopicIdentifier topicId,
            @Nullable GameIdentifier sourceGameId
    ) implements ChallengeCommand {
    }

    /** L'adversaire accepte : le salon des deux joueurs se prépare ensuite ({@code ChallengeRoomSaga}). */
    @Command
    record AcceptChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            PlayerIdentifier playerId
    ) implements ChallengeCommand {
    }

    /** L'adversaire refuse. */
    @Command
    record DeclineChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            PlayerIdentifier playerId
    ) implements ChallengeCommand {
    }

    /** Le lanceur renvoie son défi, au plus toutes les 10 min. */
    @Command
    record RemindChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            PlayerIdentifier playerId
    ) implements ChallengeCommand {
    }

    /** Annule le défi au nom de son lanceur : retrait, blocage ou suppression de compte. */
    @Command
    record CancelChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            PlayerIdentifier playerId,
            ChallengeCancelReason reason
    ) implements ChallengeCommand {
    }

    /** Saga : le salon du défi accepté existe. */
    @Command
    record OpenChallengeRoomCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId,
            RoomIdentifier roomId
    ) implements ChallengeCommand {
    }

    /** Saga ou balayeur : le salon du défi accepté n'a pas été créé à temps. */
    @Command
    record FailChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId
    ) implements ChallengeCommand {
    }

    /** Balayeur : l'échéance est passée, sa deadline perdue ; sans effet avant. */
    @Command
    record ExpireChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId
    ) implements ChallengeCommand {
    }

    /** Balayeur : purge d'un défi terminé après sa rétention, sa deadline perdue. */
    @Command
    record PurgeChallengeCommand(
            @TargetAggregateIdentifier ChallengeIdentifier challengeId
    ) implements ChallengeCommand {
    }
}
