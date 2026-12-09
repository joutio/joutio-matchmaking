package com.joutio.matchmaking.domain.command;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCancelReason;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.axonframework.modelling.command.TargetAggregateIdentifier;
import org.jmolecules.architecture.cqrs.Command;

import java.time.Instant;
import java.util.Set;

/** Commandes de la recherche d'appariement public (« Défier le monde »). Chacune porte son instant. */
public sealed interface MatchmakingCommand {

    MatchmakingIdentifier matchmakingId();

    /**
     * Lance une recherche dans un sujet. Le BFF prépare l'Elo, la couverture linguistique du sujet et les joueurs à
     * exclure (blocages) : la saga n'interroge aucun service.
     */
    @Command
    record StartMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier playerId,
            TopicIdentifier topicId,
            Rating rating,
            Set<Language> languages,
            TopicLanguageCoverage topicCoverage,
            ExcludedPlayers excludedPlayers,
            Instant startedAt
    ) implements MatchmakingCommand {
    }

    /** Annule une recherche en cours, au nom de son joueur. */
    @Command
    record CancelMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier playerId,
            MatchmakingCancelReason reason,
            Instant cancelledAt
    ) implements MatchmakingCommand {
    }

    /** Saga : la salle d'appariement est créée avec cet adversaire. */
    @Command
    record MarkMatchmakingMatchedCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            PlayerIdentifier opponentId,
            RoomIdentifier roomId,
            Instant matchedAt
    ) implements MatchmakingCommand {
    }

    /** Saga : la salle d'appariement n'a pas pu être créée. */
    @Command
    record FailMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            MatchmakingFailureReason reason,
            Instant failedAt
    ) implements MatchmakingCommand {
    }

    /** Saga, balayeur : la fenêtre de recherche est écoulée sans adversaire. */
    @Command
    record ExpireMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            Instant expiredAt
    ) implements MatchmakingCommand {
    }

    /** Saga, balayeur : purge d'une recherche terminée, après sa rétention. */
    @Command
    record PurgeMatchmakingCommand(
            @TargetAggregateIdentifier MatchmakingIdentifier matchmakingId,
            Instant purgedAt
    ) implements MatchmakingCommand {
    }
}
