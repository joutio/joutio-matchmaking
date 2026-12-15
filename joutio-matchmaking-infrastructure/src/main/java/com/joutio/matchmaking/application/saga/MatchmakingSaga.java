package com.joutio.matchmaking.application.saga;

import com.joutio.matchmaking.domain.command.MatchmakingCommand;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.MatchmakingEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ExcludedPlayers;
import com.joutio.matchmaking.domain.model.MatchmakingCandidate;
import com.joutio.matchmaking.domain.model.MatchmakingFailureReason;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.port.out.MatchmakingPoolPort;
import com.joutio.microservice.core.domain.model.i18n.Language;
import lombok.Getter;
import lombok.Setter;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.messaging.interceptors.ExceptionHandler;
import org.axonframework.modelling.saga.EndSaga;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * L'appariement public. Le dernier arrivé cherche une recherche plus ancienne et compatible (même sujet, Elo proche,
 * langues couvertes par le sujet, aucun blocage entre eux), réserve la paire et crée leur salle. Les deux recherches ne
 * sont appariées qu'à l'accusé {@code RoomCreatedEvent}, pour que le client n'apprenne jamais une salle avant qu'elle
 * existe. Sans adversaire à l'échéance, la recherche expire : le client propose de relancer ou de s'entraîner.
 */
@Saga
@ProcessingGroup("matchmaking-saga")
public class MatchmakingSaga {

    private static final Logger logger = LoggerFactory.getLogger(MatchmakingSaga.class);
    private static final int CANDIDATE_LIMIT = 10;

    @Autowired
    private transient CommandGateway commandGateway;

    @Autowired
    private transient DeadlineManager deadlineManager;

    @Autowired
    private transient Clock clock;

    @Autowired
    private transient MatchmakingPoolPort pool;

    @Getter
    @Setter
    private MatchmakingIdentifier matchmakingId;

    @Getter
    @Setter
    private PlayerIdentifier playerId;

    @Getter
    @Setter
    private Instant deadlineAt;

    @Getter
    @Setter
    private TopicIdentifier topicId;

    @Getter
    @Setter
    private Rating rating;

    @Getter
    @Setter
    private Set<Language> languages;

    @Getter
    @Setter
    private TopicLanguageCoverage topicCoverage;

    @Getter
    @Setter
    private ExcludedPlayers excludedPlayers;

    @Getter
    @Setter
    private Instant startedAt;

    @Getter
    @Setter
    private @Nullable String searchDeadlineId;

    @Getter
    @Setter
    private @Nullable String retryDeadlineId;

    @Getter
    @Setter
    private @Nullable MatchmakingIdentifier otherMatchmakingId;

    @Getter
    @Setter
    private @Nullable PlayerIdentifier otherPlayerId;

    @Getter
    @Setter
    private @Nullable String roomCreationDeadlineId;

    @Getter
    @Setter
    private @Nullable String purgeDeadlineId;

    @StartSaga
    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingStartedEvent event) {
        this.matchmakingId = event.matchmakingId();
        this.playerId = event.playerId();
        this.topicId = event.topicId();
        this.rating = event.rating();
        this.languages = event.languages();
        this.topicCoverage = event.topicCoverage();
        this.excludedPlayers = event.excludedPlayers();
        this.startedAt = event.startedAt();
        this.deadlineAt = event.deadlineAt();
        this.searchDeadlineId = deadlineManager.schedule(deadlineAt, Deadline.MATCHMAKING_SEARCH);
        if (!searchForOpponent()) {
            scheduleRetry();
        }
    }

    /**
     * Relit le pool tant que la recherche court : la projection peut être en retard d'un événement, et deux recherches
     * compatibles arrivées à quelques millisecondes d'écart ne doivent pas se manquer.
     */
    @DeadlineHandler(deadlineName = Deadline.MATCHMAKING_RETRY)
    public void onRetry() {
        retryDeadlineId = null;
        if (otherMatchmakingId != null || roomCreationDeadlineId != null || pool.isClaimed(matchmakingId)) {
            // Réservée par une autre recherche : son RoomCreatedEvent (ou son échec) mettra fin à cette recherche.
            return;
        }
        if (!searchForOpponent()) {
            scheduleRetry();
        }
    }

    /** Relance dans l'intervalle, compté par le gestionnaire de deadlines : l'échéance de la recherche l'arrête. */
    private void scheduleRetry() {
        if (retryDeadlineId == null && clock.instant().isBefore(deadlineAt)) {
            retryDeadlineId = deadlineManager.schedule(Deadline.MATCHMAKING_RETRY_INTERVAL, Deadline.MATCHMAKING_RETRY);
        }
    }

    /** @return vrai si un adversaire compatible a été réservé et la salle demandée */
    private boolean searchForOpponent() {
        if (pool.isClaimed(matchmakingId)) {
            // Une autre recherche nous a réservés comme candidat : attendre son RoomCreatedEvent.
            return false;
        }
        for (MatchmakingCandidate candidate : pool.candidates(topicId, rating, playerId, CANDIDATE_LIMIT)) {
            if (compatible(candidate) && pool.claimPair(matchmakingId, candidate.matchmakingId())) {
                createRoom(candidate);
                return true;
            }
        }
        return false;
    }

    /** Une recherche plus ancienne, sans blocage, et assez de questions dans l'union des langues. */
    private boolean compatible(MatchmakingCandidate candidate) {
        if (!candidate.startedAt().isBefore(startedAt)) {
            return false;
        }
        if (excludedPlayers.contains(candidate.playerId())) {
            return false;
        }
        Set<Language> languages = new HashSet<>(this.languages);
        languages.addAll(candidate.languages());
        return topicCoverage.approvedCountFor(languages) >= RoomRules.QUESTIONS_PER_GAME;
    }

    private void createRoom(MatchmakingCandidate candidate) {
        RoomIdentifier roomId = roomOf(matchmakingId);
        this.otherMatchmakingId = candidate.matchmakingId();
        this.otherPlayerId = candidate.playerId();
        cancelSearch();
        SagaLifecycle.associateWith("roomId", roomId.value());
        Instant now = clock.instant();
        this.roomCreationDeadlineId = deadlineManager.schedule(
                now.plus(Deadline.MATCHMAKING_ROOM_CREATION_TIMEOUT),
                Deadline.MATCHMAKING_ROOM_CREATION);
        logger.info("Création de salle demandée: matchmakingId={}, otherMatchmakingId={}, roomId={}",
                matchmakingId,
                otherMatchmakingId,
                roomId);
        commandGateway.send(new RoomCommand.CreateRoomCommand(
                roomId,
                topicId,
                playerId,
                candidate.playerId(),
                RoomOrigin.MATCHMAKING,
                null,
                null,
                now));
    }

    /**
     * Une recherche crée au plus une salle, dont l'identifiant dérive du ticket : une création rejouée vise la même
     * salle au lieu d'en ouvrir une seconde. Le préfixe évite la collision d'identifiant avec l'agrégat
     * {@code Matchmaking} dans le même event store (identifiants uniques par service).
     */
    private static RoomIdentifier roomOf(MatchmakingIdentifier matchmakingId) {
        return new RoomIdentifier("room-" + matchmakingId.value());
    }

    @DeadlineHandler(deadlineName = Deadline.MATCHMAKING_SEARCH)
    public void onSearchEnded() {
        commandGateway.send(new MatchmakingCommand.ExpireMatchmakingCommand(matchmakingId, deadlineAt));
    }

    /** La salle existe : les deux recherches sont appariées. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomCreatedEvent event) {
        cancelRoomCreation();
        commandGateway.send(new MatchmakingCommand.MarkMatchmakingMatchedCommand(
                matchmakingId,
                otherPlayerId,
                event.roomId(),
                event.createdAt()));
        commandGateway.send(new MatchmakingCommand.MarkMatchmakingMatchedCommand(
                otherMatchmakingId,
                playerId,
                event.roomId(),
                event.createdAt()));
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomFailedEvent event) {
        failBoth(MatchmakingFailureReason.ROOM_FAILED, event.failedAt());
    }

    @DeadlineHandler(deadlineName = Deadline.MATCHMAKING_ROOM_CREATION)
    public void onRoomCreationTimeout() {
        failBoth(MatchmakingFailureReason.ROOM_CREATION_TIMEOUT, clock.instant());
    }

    private void failBoth(MatchmakingFailureReason reason, Instant failedAt) {
        cancelRoomCreation();
        logger.info("Échec de la salle d'appariement: matchmakingId={}, otherMatchmakingId={}, reason={}",
                matchmakingId,
                otherMatchmakingId,
                reason);
        commandGateway.send(new MatchmakingCommand.FailMatchmakingCommand(matchmakingId, reason, failedAt));
        commandGateway.send(new MatchmakingCommand.FailMatchmakingCommand(otherMatchmakingId, reason, failedAt));
    }

    /** Échec synchrone d'un handler (pool) : la recherche échoue au lieu de bloquer le processor. */
    @ExceptionHandler
    public void on(Exception exception) {
        logger.error("Échec de l'appariement: matchmakingId={}", matchmakingId, exception);
        commandGateway.send(new MatchmakingCommand.FailMatchmakingCommand(
                matchmakingId,
                MatchmakingFailureReason.MATCHMAKING_ERROR,
                clock.instant()));
    }

    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingMatchedEvent event) {
        end();
    }

    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingCancelledEvent event) {
        end();
    }

    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingExpiredEvent event) {
        end();
    }

    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingFailedEvent event) {
        end();
    }

    @DeadlineHandler(deadlineName = Deadline.MATCHMAKING_PURGE)
    public void onPurge() {
        commandGateway.send(new MatchmakingCommand.PurgeMatchmakingCommand(matchmakingId, clock.instant()));
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "matchmakingId")
    public void on(MatchmakingEvent.MatchmakingPurgedEvent event) {
        cancelSearch();
        cancelRoomCreation();
        if (purgeDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.MATCHMAKING_PURGE, purgeDeadlineId);
        }
    }

    /** La recherche est terminée : purge après la rétention. */
    private void end() {
        cancelSearch();
        if (purgeDeadlineId == null) {
            purgeDeadlineId = deadlineManager.schedule(Deadline.MATCHMAKING_RETENTION, Deadline.MATCHMAKING_PURGE);
        }
    }

    private void cancelSearch() {
        if (searchDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.MATCHMAKING_SEARCH, searchDeadlineId);
            searchDeadlineId = null;
        }
        if (retryDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.MATCHMAKING_RETRY, retryDeadlineId);
            retryDeadlineId = null;
        }
    }

    private void cancelRoomCreation() {
        if (roomCreationDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.MATCHMAKING_ROOM_CREATION, roomCreationDeadlineId);
            roomCreationDeadlineId = null;
        }
    }
}
