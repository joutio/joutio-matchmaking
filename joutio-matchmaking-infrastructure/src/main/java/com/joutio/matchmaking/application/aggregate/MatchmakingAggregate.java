package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.exception.MatchmakingProblems;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingRules;
import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.matchmaking.domain.model.Rating;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/**
 * Une recherche d'adversaire pour un duel public. La saga apparie deux recherches compatibles et crée leur salle ;
 * elle ne prépare jamais la partie. Les critères (sujet, Elo, langues) vivent dans {@code MatchmakingStartedEvent} :
 * l'agrégat ne garde que son joueur, son statut et sa salle.
 */
@Aggregate
public class MatchmakingAggregate implements AggregateRoot<MatchmakingAggregate, MatchmakingIdentifier> {

    @AggregateIdentifier
    private MatchmakingIdentifier matchmakingId;
    private PlayerIdentifier playerId;
    private MatchmakingStatus status;
    private @Nullable RoomIdentifier roomId;

    protected MatchmakingAggregate() {
    }

    @Override
    public MatchmakingIdentifier getId() {
        return matchmakingId;
    }

    /**
     * Lance la recherche sur un sujet publié. La recherche porte les faits lus côté commande : l'Elo (neutre sans duel
     * classé), la langue du joueur, la couverture du sujet et les joueurs en relation de blocage, jamais appariés.
     */
    @CommandHandler
    public MatchmakingAggregate(MatchmakingCommand.StartMatchmakingCommand command, DuelFactsPort facts) {
        Instant now = GenericEventMessage.clock.instant();
        PlayerIdentifier player = command.playerId();
        facts.topicOf(command.topicId()).requirePlayable();
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingStartedEvent(
                command.matchmakingId(),
                player,
                command.topicId(),
                facts.ratingOf(player).orElse(Rating.DEFAULT),
                Set.of(facts.languageOf(player)),
                facts.coverageOf(command.topicId()),
                facts.blockRelationsOf(player).excluded(),
                now,
                now.plus(MatchmakingRules.SEARCH_WINDOW)));
    }

    /** Sans effet sur une recherche terminée. */
    @CommandHandler
    public void handle(MatchmakingCommand.CancelMatchmakingCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != MatchmakingStatus.SEARCHING) {
            return;
        }
        requireOwner(command.playerId());
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingCancelledEvent(
                matchmakingId,
                command.reason(),
                now));
    }

    /** Sans effet si la recherche a déjà abouti dans cette salle. */
    @CommandHandler
    public void handle(MatchmakingCommand.MarkMatchmakingMatchedCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status == MatchmakingStatus.COMPLETED && command.roomId().equals(roomId)) {
            return;
        }
        requireSearching();
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingMatchedEvent(
                matchmakingId,
                command.opponentId(),
                command.roomId(),
                now));
    }

    /** Sans effet sur une recherche terminée. */
    @CommandHandler
    public void handle(MatchmakingCommand.FailMatchmakingCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != MatchmakingStatus.SEARCHING) {
            return;
        }
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingFailedEvent(
                matchmakingId,
                command.reason(),
                now));
    }

    /** Sans effet sur une recherche terminée : le client propose alors de relancer ou de s'entraîner. */
    @CommandHandler
    public void handle(MatchmakingCommand.ExpireMatchmakingCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != MatchmakingStatus.SEARCHING) {
            return;
        }
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingExpiredEvent(matchmakingId, now));
    }

    @CommandHandler
    public void handle(MatchmakingCommand.PurgeMatchmakingCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        AggregateLifecycle.apply(new MatchmakingEvent.MatchmakingPurgedEvent(matchmakingId, now));
    }

    private void requireOwner(PlayerIdentifier requester) {
        if (!playerId.equals(requester)) {
            throw new MatchmakingProblems.PlayerNotInMatchmakingProblem(matchmakingId, requester);
        }
    }

    private void requireSearching() {
        if (status != MatchmakingStatus.SEARCHING) {
            throw new MatchmakingProblems.MatchmakingNotSearchingProblem(matchmakingId, status);
        }
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingStartedEvent event) {
        this.matchmakingId = event.matchmakingId();
        this.playerId = event.playerId();
        this.status = MatchmakingStatus.SEARCHING;
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingMatchedEvent event) {
        this.status = MatchmakingStatus.COMPLETED;
        this.roomId = event.roomId();
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingCancelledEvent event) {
        this.status = MatchmakingStatus.CANCELLED;
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingExpiredEvent event) {
        this.status = MatchmakingStatus.EXPIRED;
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingFailedEvent event) {
        this.status = MatchmakingStatus.FAILED;
    }

    @EventSourcingHandler
    public void on(MatchmakingEvent.MatchmakingPurgedEvent event) {
        AggregateLifecycle.markDeleted();
    }
}
