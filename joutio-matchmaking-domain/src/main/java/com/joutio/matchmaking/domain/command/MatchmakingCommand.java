package com.joutio.matchmaking.domain.command;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;

/** Commandes de la recherche d'appariement public (« Défier le monde »). Aucune ne porte d'instant : le handler le fixe. */
public sealed interface MatchmakingCommand {

    MatchmakingIdentifier matchmakingId();

    /**
     * Lance une recherche dans un sujet : seulement l'intention du joueur. L'agrégat lit côté commande l'Elo, la langue,
     * la couverture du sujet et les joueurs en relation de blocage, et les porte dans {@code MatchmakingStartedEvent} :
     * la saga compare localement, sans requête. L'identifiant est préparé par l'appelant.
     */
    @Command
    record StartMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier playerId,
            TopicIdentifier topicId
    ) implements MatchmakingCommand {
    }

    /** Annule une recherche en cours, au nom de son joueur. */
    @Command
    record CancelMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier playerId,
            MatchmakingCancelReason reason
    ) implements MatchmakingCommand {
    }

    /** Saga : la salle d'appariement est créée avec cet adversaire. */
    @Command
    record MarkMatchmakingMatchedCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier opponentId,
            RoomIdentifier roomId
    ) implements MatchmakingCommand {
    }

    /** Saga : la salle d'appariement n'a pas pu être créée. */
    @Command
    record FailMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            MatchmakingFailureReason reason
    ) implements MatchmakingCommand {
    }

    /** Saga, balayeur : la fenêtre de recherche est écoulée sans adversaire. */
    @Command
    record ExpireMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId
    ) implements MatchmakingCommand {
    }

    /** Saga, balayeur : purge d'une recherche terminée, après sa rétention. */
    @Command
    record PurgeMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId
    ) implements MatchmakingCommand {
    }
}
