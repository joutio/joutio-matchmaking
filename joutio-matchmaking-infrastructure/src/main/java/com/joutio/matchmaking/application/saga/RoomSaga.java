package com.joutio.matchmaking.application.saga;

import com.joutio.game.domain.event.GameEvent;
import com.joutio.matchmaking.application.service.GamePreparationService;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayedQuestions;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.QuestionDifficulty;
import com.joutio.matchmaking.domain.model.QuestionLevelRules;
import com.joutio.matchmaking.domain.model.RoomFailureReason;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.domain.port.out.PlayedQuestionsPort;
import com.joutio.matchmaking.domain.port.out.QuestionDrawPort;
import com.joutio.matchmaking.domain.port.out.TopicAvailabilityPort;
import com.joutio.microservice.core.domain.model.i18n.Language;
import lombok.Getter;
import lombok.Setter;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventhandling.Timestamp;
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
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Seul créateur de partie : la salle réunit ses deux joueurs, puis prépare la partie étape par étape.
 *
 * <ol>
 *   <li>{@code RoomAllPlayersPresentEvent} : les profils sont déjà portés par les entrées ;</li>
 *   <li>{@code RoomPlayersLoadedEvent} : questions déjà jouées ({@link PlayedQuestionsPort}, game) ;</li>
 *   <li>{@code RoomPlayedQuestionsLoadedEvent} : tirage ({@link QuestionDrawPort}, theme) ;</li>
 *   <li>{@code RoomQuestionsLoadedEvent} : le sujet est-il toujours publié ({@link TopicAvailabilityPort}) ;</li>
 *   <li>{@code RoomTopicAvailableEvent} : {@code CreateGameCommand}, accusé attendu par {@code GameCreatedEvent}.</li>
 * </ol>
 *
 * <p>Chaque requête est non bloquante : son callback envoie la commande {@code Mark*} qui porte le résultat, ou
 * {@code FailRoomCommand}, et ne lit ni ne modifie jamais la saga. L'expiration suit l'échéance de l'étape en cours ;
 * une salle terminée est purgée après sa rétention.
 */
@Saga
@ProcessingGroup("room-saga")
public class RoomSaga {

    private static final Logger logger = LoggerFactory.getLogger(RoomSaga.class);

    @Autowired
    private transient CommandGateway commandGateway;

    @Autowired
    private transient DeadlineManager deadlineManager;

    @Autowired
    private transient Clock clock;

    @Autowired
    private transient PlayedQuestionsPort playedQuestionsPort;

    @Autowired
    private transient QuestionDrawPort questionDrawPort;

    @Autowired
    private transient TopicAvailabilityPort topicAvailabilityPort;

    @Autowired
    private transient GamePreparationService gamePreparationService;

    @Autowired
    private transient RoomFailureRecorder failureRecorder;

    @Autowired
    private transient RoomInvitationRecorder invitationRecorder;

    @Getter
    @Setter
    private RoomIdentifier roomId;

    @Getter
    @Setter
    private TopicIdentifier topicId;

    @Getter
    @Setter
    private RoomOrigin origin;

    @Getter
    @Setter
    private @Nullable BotDifficulty botDifficulty;

    @Getter
    @Setter
    private PlayerIdentifier initiatorId;

    /** L'invité nommé à la création, ou le premier venu d'un salon partagé. */
    @Getter
    @Setter
    private @Nullable PlayerIdentifier inviteeId;

    @Getter
    @Setter
    private @Nullable PlayerSnapshot initiator;

    /** Le profil de l'invité humain ; le bot n'en a pas. */
    @Getter
    @Setter
    private @Nullable PlayerSnapshot invitee;

    /** Défi en attente de réponse : une annulation ou une expiration le compte comme invitation sans suite. */
    @Getter
    @Setter
    private boolean invitationPending;

    @Getter
    @Setter
    private Instant expiresAt;

    @Getter
    @Setter
    private @Nullable String expiryDeadlineId;

    @Getter
    @Setter
    private @Nullable DrawnQuestions questions;

    @Getter
    @Setter
    private @Nullable GameIdentifier gameId;

    @Getter
    @Setter
    private @Nullable String gameCreationDeadlineId;

    @Getter
    @Setter
    private @Nullable String purgeDeadlineId;

    @StartSaga
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomCreatedEvent event) {
        this.roomId = event.roomId();
        this.topicId = event.topicId();
        this.origin = event.origin();
        this.botDifficulty = event.botDifficulty();
        this.initiatorId = event.initiatorId();
        this.inviteeId = event.inviteeId();
        this.invitationPending = event.status() == RoomStatus.INVITED;
        if (invitationPending) {
            invitationRecorder.record(origin, RoomInvitationRecorder.Outcome.SENT);
        }
        scheduleExpiry(event.expiresAt());
        logger.info("Salle créée: roomId={}, origin={}, status={}, expiresAt={}",
                roomId,
                origin,
                event.status(),
                expiresAt);
    }

    /** Invitation acceptée : l'échéance devient celle de l'attente des joueurs. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomAcceptedEvent event) {
        endInvitation(RoomInvitationRecorder.Outcome.ACCEPTED);
        cancelExpiry();
        scheduleExpiry(event.expiresAt());
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomDeclinedEvent event) {
        endInvitation(RoomInvitationRecorder.Outcome.DECLINED);
        end();
    }

    /** Une entrée porte le profil que le BFF a préparé ; le bot n'en a pas. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomEnteredEvent event) {
        PlayerSnapshot player = event.player();
        if (player == null) {
            return;
        }
        if (event.playerId().equals(initiatorId)) {
            this.initiator = player;
        } else {
            this.inviteeId = event.playerId();
            this.invitee = player;
        }
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomAllPlayersPresentEvent event) {
        cancelExpiry();
        commandGateway.send(new RoomCommand.MarkRoomPlayersLoadedCommand(roomId, event.presentAt()));
    }

    /** Étape des questions déjà jouées par les joueurs humains. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomPlayersLoadedEvent event) {
        Set<PlayerIdentifier> playerIds = humanPlayerIds();
        Step step = step("step=played-questions, topicId=" + topicId + ", players=" + playerIds);
        playedQuestionsPort.played(topicId, playerIds)
                .orTimeout(Deadline.ROOM_PREPARATION_STEP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .whenComplete((playedQuestions, failure) -> {
                    if (failure == null) {
                        step.send(new RoomCommand.MarkRoomPlayedQuestionsLoadedCommand(
                                step.roomId(),
                                playedQuestions,
                                step.now()));
                        return;
                    }
                    RoomFailureReason reason = RoomFailureReason.PLAYED_QUESTIONS_FAILED;
                    if (RoomFailureRecorder.isTimeout(failure)) {
                        reason = RoomFailureReason.PLAYED_QUESTIONS_TIMEOUT;
                    }
                    step.fail(reason, failure);
                });
    }

    /** Étape du tirage : jamais jouées et difficulté cible d'abord, selon la maîtrise moyenne des joueurs. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomPlayedQuestionsLoadedEvent event) {
        PlayedQuestions playedQuestions = event.playedQuestions();
        QuestionDifficulty target = QuestionLevelRules.targetFor(topicXpOf(initiator), topicXpOf(invitee));
        Set<Language> languages = languages();
        Step step = step("step=question-draw, topicId=" + topicId
                + ", languages=" + languages
                + ", target=" + target
                + ", played=" + playedQuestions.values().size());
        questionDrawPort.draw(topicId, languages, target, playedQuestions)
                .orTimeout(Deadline.ROOM_PREPARATION_STEP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .whenComplete((drawn, failure) -> {
                    if (failure == null) {
                        step.send(new RoomCommand.MarkRoomQuestionsLoadedCommand(step.roomId(), drawn, step.now()));
                        return;
                    }
                    RoomFailureReason reason = RoomFailureReason.QUESTION_DRAW_FAILED;
                    if (RoomFailureRecorder.isTimeout(failure)) {
                        reason = RoomFailureReason.QUESTION_DRAW_TIMEOUT;
                    }
                    step.fail(reason, failure);
                });
    }

    /** Questions tirées : une par manche dans les langues des joueurs, puis le sujet doit être toujours publié. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomQuestionsLoadedEvent event) {
        this.questions = event.questions();
        if (!questions.enough()) {
            fail(RoomFailureReason.TOPIC_NOT_AVAILABLE_IN_LANGUAGE,
                    "step=question-draw, topicId=" + topicId
                            + ", languages=" + languages()
                            + ", drawn=" + questions.count(),
                    null);
            return;
        }
        Step step = step("step=topic-availability, topicId=" + topicId);
        topicAvailabilityPort.published(topicId)
                .orTimeout(Deadline.ROOM_PREPARATION_STEP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
                .whenComplete((published, failure) -> {
                    if (failure != null) {
                        step.fail(RoomFailureReason.TOPIC_CHECK_FAILED, failure);
                    } else if (published) {
                        step.send(new RoomCommand.MarkRoomTopicAvailableCommand(step.roomId(), step.now()));
                    } else {
                        step.fail(RoomFailureReason.TOPIC_UNAVAILABLE, null);
                    }
                });
    }

    /** Le sujet est jouable : création de la partie, accusé attendu par {@code GameCreatedEvent}. */
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomTopicAvailableEvent event) {
        this.gameId = new GameIdentifier(UUID.randomUUID().toString());
        SagaLifecycle.associateWith("gameId", gameId.value());
        this.gameCreationDeadlineId = deadlineManager.schedule(
                event.checkedAt().plus(Deadline.ROOM_GAME_CREATION_TIMEOUT),
                Deadline.ROOM_GAME_CREATION);
        GamePreparationService.RoomPlayers players = new GamePreparationService.RoomPlayers(
                initiatorId,
                initiator,
                inviteeId,
                invitee,
                botDifficulty);
        logger.info("Création de partie demandée: roomId={}, gameId={}", roomId, gameId);
        commandGateway.send(gamePreparationService.createGameCommand(gameId, topicId, players, questions));
    }

    @SagaEventHandler(associationProperty = "gameId")
    public void on(GameEvent.GameCreatedEvent event, @Timestamp Instant createdAt) {
        cancelGameCreation();
        commandGateway.send(new RoomCommand.MarkRoomGameCreatedCommand(roomId, gameId, createdAt));
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomGameCreatedEvent event) {
        commandGateway.send(new RoomCommand.CompleteRoomCommand(roomId, event.gameId(), event.gameCreatedAt()));
    }

    @DeadlineHandler(deadlineName = Deadline.ROOM_GAME_CREATION)
    public void onGameCreationTimeout() {
        fail(RoomFailureReason.GAME_CREATION_TIMEOUT, "step=game-creation, gameId=" + gameId, null);
    }

    /** L'échéance de l'étape : l'agrégat ignore une expiration antérieure à l'échéance en cours. */
    @DeadlineHandler(deadlineName = Deadline.ROOM_EXPIRY)
    public void onExpiry() {
        commandGateway.send(new RoomCommand.ExpireRoomCommand(roomId, expiresAt));
    }

    /** Échec synchrone d'un handler : la salle échoue au lieu de bloquer le processor. */
    @ExceptionHandler
    public void on(Exception exception) {
        fail(RoomFailureReason.ROOM_PREPARATION_FAILED, "step=saga, topicId=" + topicId, exception);
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomCancelledEvent event) {
        endInvitation(RoomInvitationRecorder.Outcome.CANCELLED);
        end();
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomExpiredEvent event) {
        endInvitation(RoomInvitationRecorder.Outcome.EXPIRED);
        end();
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomFailedEvent event) {
        end();
    }

    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomCompletedEvent event) {
        end();
    }

    @DeadlineHandler(deadlineName = Deadline.ROOM_PURGE)
    public void onPurge() {
        commandGateway.send(new RoomCommand.PurgeRoomCommand(roomId, clock.instant()));
    }

    @EndSaga
    @SagaEventHandler(associationProperty = "roomId")
    public void on(RoomEvent.RoomPurgedEvent event) {
        cancelExpiry();
        cancelGameCreation();
        if (purgeDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.ROOM_PURGE, purgeDeadlineId);
        }
    }

    // ── Étapes ──

    /**
     * Ce qu'un callback asynchrone peut utiliser : des références capturées sur le thread de la saga, jamais la saga
     * elle-même.
     */
    private record Step(RoomIdentifier roomId,
                        String context,
                        CommandGateway commandGateway,
                        RoomFailureRecorder failureRecorder,
                        Clock clock) {

        Instant now() {
            return clock.instant();
        }

        void send(RoomCommand command) {
            commandGateway.send(command);
        }

        void fail(RoomFailureReason reason, @Nullable Throwable cause) {
            failureRecorder.record(roomId, reason, context, cause);
            commandGateway.send(new RoomCommand.FailRoomCommand(roomId, reason, now()));
        }
    }

    private Step step(String context) {
        return new Step(roomId, context, commandGateway, failureRecorder, clock);
    }

    private void fail(RoomFailureReason reason, String context, @Nullable Throwable cause) {
        step(context).fail(reason, cause);
    }

    /** Le bot d'un entraînement n'a pas d'historique. */
    private Set<PlayerIdentifier> humanPlayerIds() {
        Set<PlayerIdentifier> playerIds = new HashSet<>();
        playerIds.add(initiatorId);
        if (invitee != null) {
            playerIds.add(inviteeId);
        }
        return playerIds;
    }

    private Set<Language> languages() {
        Set<Language> languages = new HashSet<>();
        languages.add(initiator.language());
        if (invitee != null) {
            languages.add(invitee.language());
        }
        return languages;
    }

    private static @Nullable TopicXp topicXpOf(@Nullable PlayerSnapshot player) {
        if (player == null) {
            return null;
        }
        return player.topicXp();
    }

    // ── Deadlines ──

    private void scheduleExpiry(Instant at) {
        this.expiresAt = at;
        this.expiryDeadlineId = deadlineManager.schedule(at, Deadline.ROOM_EXPIRY);
    }

    private void cancelExpiry() {
        if (expiryDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.ROOM_EXPIRY, expiryDeadlineId);
            expiryDeadlineId = null;
        }
    }

    private void cancelGameCreation() {
        if (gameCreationDeadlineId != null) {
            deadlineManager.cancelSchedule(Deadline.ROOM_GAME_CREATION, gameCreationDeadlineId);
            gameCreationDeadlineId = null;
        }
    }

    /** La salle est terminée : plus d'échéance ni d'accusé attendu, purge après la rétention. */
    private void end() {
        cancelExpiry();
        cancelGameCreation();
        if (purgeDeadlineId == null) {
            purgeDeadlineId = deadlineManager.schedule(Deadline.ROOM_RETENTION, Deadline.ROOM_PURGE);
        }
    }

    private void endInvitation(RoomInvitationRecorder.Outcome outcome) {
        if (invitationPending) {
            invitationPending = false;
            invitationRecorder.record(origin, outcome);
        }
    }
}
