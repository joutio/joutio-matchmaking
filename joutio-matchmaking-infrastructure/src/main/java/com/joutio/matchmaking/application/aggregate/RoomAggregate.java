package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.application.entity.RoomParticipantEntity;
import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Une salle de duel : salon partagé, entraînement contre le bot, salon d'un défi accepté, ou appariement.
 *
 * <p>La salle attend la présence de ses deux joueurs, constatée par le BFF. Le premier venu d'un salon partagé en
 * devient l'invité ; le bot d'un entraînement est présent dès la création. Salon partagé et entraînement sont jugés à
 * leur ouverture, et chaque entrée à son arrivée, sur les faits recopiés côté commande ({@link DuelFactsPort}) ; la
 * salle d'un défi ou d'un appariement a été jugée en amont. Les deux présents, la préparation avance au fil des étapes
 * de {@code RoomSaga} ; une préparation engagée ne se quitte plus, seul l'initiateur peut encore annuler. Une salle
 * terminée est purgée après sa rétention.
 */
@Aggregate
public class RoomAggregate implements AggregateRoot<RoomAggregate, RoomIdentifier> {

    @AggregateIdentifier
    private RoomIdentifier roomId;
    private TopicIdentifier topicId;
    private RoomOrigin origin;
    private @Nullable GameIdentifier sourceGameId;
    private RoomStatus status;
    private final List<RoomParticipantEntity> participants = new ArrayList<>();
    private Instant expiresAt;
    private boolean topicAvailable;

    protected RoomAggregate() {
    }

    @Override
    public RoomIdentifier getId() {
        return roomId;
    }

    /** Un salon partagé : sujet publié, un seul par sujet, dans le quota du plan. */
    @CommandHandler
    public RoomAggregate(RoomCommand.CreateSharedRoomCommand command, DuelFactsPort facts) {
        Instant now = GenericEventMessage.clock.instant();
        facts.topicOf(command.topicId()).requirePlayable();
        facts.openRoomsOf(command.initiatorId())
                .requireSharedRoomAllowed(command.topicId(), facts.planOf(command.initiatorId()));
        open(command.roomId(), command.topicId(), command.initiatorId(), null, RoomOrigin.SHARED, null, null,
                now);
    }

    /** Un entraînement : sujet publié, dans le quota des salons bot ; le bot y entre aussitôt. */
    @CommandHandler
    public RoomAggregate(RoomCommand.CreateBotRoomCommand command, DuelFactsPort facts) {
        Instant now = GenericEventMessage.clock.instant();
        facts.topicOf(command.topicId()).requirePlayable();
        facts.openRoomsOf(command.initiatorId()).requireBotRoomAllowed(facts.planOf(command.initiatorId()));
        BotDifficulty difficulty = command.botDifficulty();
        if (difficulty == null) {
            difficulty = BotDifficulty.NORMAL;
        }
        open(command.roomId(), command.topicId(), command.initiatorId(),
                new PlayerIdentifier(JoutioConstants.SYSTEM_USER_ID), RoomOrigin.BOT, difficulty, null,
                now);
    }

    /** Le salon d'un défi accepté, ou d'une revanche s'il porte sa partie d'origine. */
    @CommandHandler
    public RoomAggregate(RoomCommand.CreateChallengeRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        RoomOrigin challengeOrigin = RoomOrigin.CHALLENGE;
        if (command.sourceGameId() != null) {
            challengeOrigin = RoomOrigin.REMATCH;
        }
        open(command.roomId(), command.topicId(), command.challengerId(), command.opponentId(), challengeOrigin, null,
                command.sourceGameId(), now);
    }

    /** Le salon de deux joueurs appariés. */
    @CommandHandler
    public RoomAggregate(RoomCommand.CreateMatchedRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        open(command.roomId(), command.topicId(), command.initiatorId(), command.inviteeId(), RoomOrigin.MATCHMAKING,
                null, null, now);
    }

    /**
     * Un joueur entre ; sans effet s'il est déjà présent ou si la salle est terminée. Le sujet doit être publié, et le
     * second joueur d'un salon partagé sans blocage avec son initiateur ; son instantané est lu côté commande. Les deux
     * présents, la préparation démarre.
     */
    @CommandHandler
    public void handle(RoomCommand.EnterRoomCommand command, DuelFactsPort facts) {
        Instant now = GenericEventMessage.clock.instant();
        if (status.isTerminal()) {
            return;
        }
        PlayerIdentifier playerId = command.playerId();
        RoomParticipantEntity participant = participantOrNull(playerId);
        if (participant == null) {
            requireRoomForGuest(playerId);
        } else if (participant.present()) {
            return;
        }
        facts.topicOf(topicId).requirePlayable();
        PlayerIdentifier initiatorId = initiator().getId();
        if (origin == RoomOrigin.SHARED && !initiatorId.equals(playerId)) {
            facts.blockRelationsOf(playerId).requireNotBlockedWith(initiatorId);
        }
        PlayerSnapshot snapshot = facts.snapshotOf(playerId, topicId)
                .orElseThrow(() -> new DuelProblems.PlayerNotFoundProblem(playerId));
        Set<PlayerIdentifier> roomPlayerIds = humanPlayerIds();
        roomPlayerIds.add(playerId);
        AggregateLifecycle.apply(new RoomEvent.RoomEnteredEvent(
                roomId,
                playerId,
                snapshot,
                Set.copyOf(roomPlayerIds),
                now));
        if (allPlayersPresent()) {
            AggregateLifecycle.apply(new RoomEvent.RoomAllPlayersPresentEvent(roomId, now));
        }
    }

    /**
     * Le joueur n'est plus présent ; il reste dans la salle. Sans effet s'il était déjà absent, ou une fois la
     * préparation engagée.
     */
    @CommandHandler
    public void handle(RoomCommand.LeaveRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status.isTerminal()) {
            return;
        }
        RoomParticipantEntity participant = requireParticipant(command.playerId());
        if (status != RoomStatus.WAITING_PLAYERS || !participant.present()) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomLeftEvent(
                roomId,
                command.playerId(),
                command.reason(),
                Set.copyOf(humanPlayerIds()),
                now));
    }

    /** Un joueur présent appelle l'absent ; sans effet une fois la préparation engagée ou la salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.RemindRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status == RoomStatus.WAITING_PLAYERS) {
            remindAbsentPlayer(command.playerId(), now);
        }
    }

    /** L'initiateur annule, à toute étape ; sans effet sur une salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.CancelRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status.isTerminal()) {
            return;
        }
        requireInitiator(command.playerId());
        AggregateLifecycle.apply(new RoomEvent.RoomCancelledEvent(
                roomId,
                command.playerId(),
                command.reason(),
                Set.copyOf(humanPlayerIds()),
                now));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomPlayersLoadedCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.FETCHING_PLAYERS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomPlayersLoadedEvent(roomId, now));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomPlayedQuestionsLoadedCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.FETCHING_PLAYED_QUESTIONS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomPlayedQuestionsLoadedEvent(
                roomId,
                command.playedQuestions(),
                now));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomQuestionsLoadedCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.FETCHING_QUESTIONS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomQuestionsLoadedEvent(
                roomId,
                command.questions(),
                now));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomTopicAvailableCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.CREATING_GAME || topicAvailable) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomTopicAvailableEvent(roomId, now));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomGameCreatedCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.CREATING_GAME) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomGameCreatedEvent(
                roomId,
                command.gameId(),
                now));
    }

    /** La partie est créée ; sans effet avant l'accusé de game ou une fois la salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.CompleteRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != RoomStatus.GAME_CREATED) {
            return;
        }
        requireAllPlayersPresent();
        AggregateLifecycle.apply(new RoomEvent.RoomCompletedEvent(
                roomId,
                command.gameId(),
                origin,
                initiator().getId(),
                Set.copyOf(humanPlayerIds()),
                now));
    }

    @CommandHandler
    public void handle(RoomCommand.FailRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status.isTerminal()) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomFailedEvent(roomId, command.reason(), now));
    }

    /** Sans effet avant l'échéance. */
    @CommandHandler
    public void handle(RoomCommand.ExpireRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        if (status.isTerminal() || now.isBefore(expiresAt)) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomExpiredEvent(
                roomId,
                Set.copyOf(humanPlayerIds()),
                now));
    }

    @CommandHandler
    public void handle(RoomCommand.PurgeRoomCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        AggregateLifecycle.apply(new RoomEvent.RoomPurgedEvent(roomId, now));
    }

    private void remindAbsentPlayer(PlayerIdentifier playerId, Instant remindedAt) {
        RoomParticipantEntity participant = requireParticipant(playerId);
        if (!participant.present()) {
            throw new RoomProblems.RoomReminderNotAllowedProblem(roomId, playerId);
        }
        RoomParticipantEntity target = otherParticipantOrNull(playerId);
        if (target == null || target.present() || origin.inviteePresentAtCreation()) {
            throw new RoomProblems.RoomReminderUnavailableProblem(roomId);
        }
        Instant lastRemindedAt = participant.remindedAt();
        if (lastRemindedAt != null) {
            Instant remindableAt = RoomRules.nextReminderAt(lastRemindedAt);
            if (remindedAt.isBefore(remindableAt)) {
                throw new RoomProblems.RoomReminderCooldownProblem(roomId, remindableAt);
            }
        }
        AggregateLifecycle.apply(new RoomEvent.RoomRemindedEvent(
                roomId,
                playerId,
                target.getId(),
                remindedAt,
                RoomRules.nextReminderAt(remindedAt)));
    }

    /** Ouvre la salle ; le bot d'un entraînement y entre aussitôt. */
    private void open(RoomIdentifier id,
                      TopicIdentifier topic,
                      PlayerIdentifier initiatorId,
                      @Nullable PlayerIdentifier inviteeId,
                      RoomOrigin roomOrigin,
                      @Nullable BotDifficulty botDifficulty,
                      @Nullable GameIdentifier sourceGame,
                      Instant createdAt) {
        AggregateLifecycle.apply(new RoomEvent.RoomCreatedEvent(
                id,
                topic,
                initiatorId,
                inviteeId,
                roomOrigin,
                botDifficulty,
                sourceGame,
                RoomRules.expiryAtCreation(createdAt),
                createdAt));
        if (roomOrigin.inviteePresentAtCreation()) {
            AggregateLifecycle.apply(new RoomEvent.RoomEnteredEvent(
                    id,
                    inviteeId,
                    null,
                    Set.of(initiatorId),
                    createdAt));
        }
    }

    // ── Validations ──

    /** Un inconnu n'entre que dans un salon partagé qui n'a pas encore d'invité. */
    private void requireRoomForGuest(PlayerIdentifier playerId) {
        if (origin.namesInvitee()) {
            throw new RoomProblems.RoomNotInvitedProblem(roomId, playerId);
        }
        if (participants.size() > 1) {
            throw new RoomProblems.RoomAlreadyFullProblem(roomId);
        }
    }

    private RoomParticipantEntity requireParticipant(PlayerIdentifier playerId) {
        RoomParticipantEntity participant = participantOrNull(playerId);
        if (participant == null) {
            throw new RoomProblems.PlayerNotInRoomProblem(roomId, playerId);
        }
        return participant;
    }

    private void requireInitiator(PlayerIdentifier playerId) {
        if (!initiator().getId().equals(playerId)) {
            throw new RoomProblems.PlayerNotInRoomProblem(roomId, playerId);
        }
    }

    private void requireAllPlayersPresent() {
        if (!allPlayersPresent()) {
            throw new RoomProblems.ParticipantNotPresentProblem(roomId);
        }
    }

    // ── État ──

    private boolean allPlayersPresent() {
        if (participants.size() < 2) {
            return false;
        }
        for (RoomParticipantEntity participant : participants) {
            if (!participant.present()) {
                return false;
            }
        }
        return true;
    }

    private RoomParticipantEntity initiator() {
        return participants.getFirst();
    }

    private @Nullable RoomParticipantEntity participantOrNull(PlayerIdentifier playerId) {
        for (RoomParticipantEntity participant : participants) {
            if (participant.getId().equals(playerId)) {
                return participant;
            }
        }
        return null;
    }

    private @Nullable RoomParticipantEntity otherParticipantOrNull(PlayerIdentifier playerId) {
        for (RoomParticipantEntity participant : participants) {
            if (!participant.getId().equals(playerId)) {
                return participant;
            }
        }
        return null;
    }

    /** Les joueurs humains de la salle : tous ses participants, sauf le bot d'un entraînement. */
    private Set<PlayerIdentifier> humanPlayerIds() {
        Set<PlayerIdentifier> playerIds = new HashSet<>();
        for (RoomParticipantEntity participant : participants) {
            boolean bot = origin.inviteePresentAtCreation() && participant.role() == RoomParticipantRole.INVITEE;
            if (!bot) {
                playerIds.add(participant.getId());
            }
        }
        return playerIds;
    }

    // ── Event sourcing ──

    @EventSourcingHandler
    public void on(RoomEvent.RoomCreatedEvent event) {
        this.roomId = event.roomId();
        this.topicId = event.topicId();
        this.origin = event.origin();
        this.sourceGameId = event.sourceGameId();
        this.status = RoomStatus.WAITING_PLAYERS;
        this.expiresAt = event.expiresAt();
        participants.add(new RoomParticipantEntity(event.initiatorId(), RoomParticipantRole.INITIATOR));
        if (event.inviteeId() != null) {
            participants.add(new RoomParticipantEntity(event.inviteeId(), RoomParticipantRole.INVITEE));
        }
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomEnteredEvent event) {
        RoomParticipantEntity participant = participantOrNull(event.playerId());
        if (participant == null) {
            participant = new RoomParticipantEntity(event.playerId(), RoomParticipantRole.GUEST);
            participants.add(participant);
        }
        participant.enter();
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomLeftEvent event) {
        requireParticipant(event.playerId()).leave();
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomRemindedEvent event) {
        requireParticipant(event.playerId()).remind(event.remindedAt());
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomAllPlayersPresentEvent event) {
        this.status = RoomStatus.FETCHING_PLAYERS;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomPlayersLoadedEvent event) {
        this.status = RoomStatus.FETCHING_PLAYED_QUESTIONS;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomPlayedQuestionsLoadedEvent event) {
        this.status = RoomStatus.FETCHING_QUESTIONS;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomQuestionsLoadedEvent event) {
        this.status = RoomStatus.CREATING_GAME;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomTopicAvailableEvent event) {
        this.topicAvailable = true;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomGameCreatedEvent event) {
        this.status = RoomStatus.GAME_CREATED;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomCancelledEvent event) {
        this.status = RoomStatus.CANCELLED;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomCompletedEvent event) {
        this.status = RoomStatus.COMPLETED;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomFailedEvent event) {
        this.status = RoomStatus.FAILED;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomExpiredEvent event) {
        this.status = RoomStatus.EXPIRED;
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomPurgedEvent event) {
        AggregateLifecycle.markDeleted();
    }
}
