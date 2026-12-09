package com.joutio.matchmaking.domain.aggregate;

import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.entity.RoomParticipantEntity;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.exception.RoomProblems;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.RoomParticipantRole;
import com.joutio.matchmaking.domain.model.RoomReminderStage;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.matchmaking.domain.model.RoomStatus;
import org.axonframework.commandhandling.CommandHandler;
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
 * Une salle de duel : défi ou revanche, salon partagé, appariement, ou entraînement contre le bot.
 *
 * <p>Un défi commence en {@code INVITED} : l'invité accepte ou refuse avant son échéance. Acceptée, ou d'emblée pour
 * les autres origines, la salle attend la présence de ses deux joueurs, constatée par le BFF. Le premier venu d'un
 * salon partagé en devient l'invité ; le bot d'un entraînement est présent dès la création. Les deux présents, la
 * préparation avance au fil des étapes de {@code RoomSaga} ; une préparation engagée ne se quitte plus, seul
 * l'initiateur peut encore annuler. Une salle terminée est purgée après sa rétention.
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
    /** Échéance de l'étape en cours : une expiration plus précoce (deadline d'une étape passée) est ignorée. */
    private Instant expiresAt;
    private Instant invitationRemindableAt;
    private boolean topicAvailable;

    protected RoomAggregate() {
    }

    @Override
    public RoomIdentifier getId() {
        return roomId;
    }

    /** Ouvre la salle ; le bot d'un entraînement y entre aussitôt. */
    @CommandHandler
    public RoomAggregate(RoomCommand.CreateRoomCommand command) {
        requireConsistentInvitee(command);
        RoomOrigin origin = command.origin();
        RoomStatus initialStatus = RoomStatus.WAITING_PLAYERS;
        if (origin.requiresAcceptance()) {
            initialStatus = RoomStatus.INVITED;
        }
        BotDifficulty botDifficulty = null;
        if (origin == RoomOrigin.BOT) {
            botDifficulty = command.botDifficulty();
            if (botDifficulty == null) {
                botDifficulty = BotDifficulty.NORMAL;
            }
        }
        AggregateLifecycle.apply(new RoomEvent.RoomCreatedEvent(
                command.roomId(),
                command.topicId(),
                command.initiatorId(),
                command.inviteeId(),
                origin,
                botDifficulty,
                command.sourceGameId(),
                initialStatus,
                RoomRules.expiryAtCreation(origin, command.createdAt()),
                command.createdAt()));
        if (origin.inviteePresentAtCreation()) {
            AggregateLifecycle.apply(new RoomEvent.RoomEnteredEvent(
                    command.roomId(),
                    command.inviteeId(),
                    null,
                    Set.of(command.initiatorId()),
                    command.createdAt()));
        }
    }

    /** L'invité accepte le défi ; sans effet s'il l'a déjà accepté. */
    @CommandHandler
    public void handle(RoomCommand.AcceptRoomInvitationCommand command) {
        requireInvitee(command.playerId());
        if (status == RoomStatus.WAITING_PLAYERS) {
            return;
        }
        requireInvitation();
        AggregateLifecycle.apply(new RoomEvent.RoomAcceptedEvent(
                roomId,
                topicId,
                initiator().getId(),
                command.playerId(),
                origin,
                command.acceptedAt().plus(RoomRules.WAITING_EXPIRY),
                command.acceptedAt()));
    }

    /** L'invité refuse le défi ; sans effet s'il l'a déjà refusé. */
    @CommandHandler
    public void handle(RoomCommand.DeclineRoomInvitationCommand command) {
        requireInvitee(command.playerId());
        if (status == RoomStatus.DECLINED) {
            return;
        }
        requireInvitation();
        AggregateLifecycle.apply(new RoomEvent.RoomDeclinedEvent(
                roomId,
                topicId,
                initiator().getId(),
                command.playerId(),
                origin,
                command.declinedAt()));
    }

    /**
     * Un joueur entre ; sans effet s'il est déjà présent ou si la salle est terminée. Les deux présents, la préparation
     * démarre.
     */
    @CommandHandler
    public void handle(RoomCommand.EnterRoomCommand command) {
        if (status.isTerminal()) {
            return;
        }
        requireNotInvited();
        PlayerIdentifier playerId = command.playerId();
        RoomParticipantEntity participant = participantOrNull(playerId);
        if (participant == null) {
            requireRoomForGuest(playerId);
        } else if (participant.present()) {
            return;
        }
        Set<PlayerIdentifier> roomPlayerIds = humanPlayerIds();
        roomPlayerIds.add(playerId);
        AggregateLifecycle.apply(new RoomEvent.RoomEnteredEvent(
                roomId,
                playerId,
                command.player(),
                Set.copyOf(roomPlayerIds),
                command.enteredAt()));
        if (allPlayersPresent()) {
            AggregateLifecycle.apply(new RoomEvent.RoomAllPlayersPresentEvent(roomId, command.enteredAt()));
        }
    }

    /**
     * Le joueur n'est plus présent ; il reste dans la salle. Sans effet s'il était déjà absent, ou une fois la
     * préparation engagée.
     */
    @CommandHandler
    public void handle(RoomCommand.LeaveRoomCommand command) {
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
                command.leftAt()));
    }

    /** Relance selon l'étape ; sans effet une fois la préparation engagée ou la salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.RemindRoomCommand command) {
        if (status == RoomStatus.INVITED) {
            remindInvitation(command.playerId(), command.remindedAt());
        } else if (status == RoomStatus.WAITING_PLAYERS) {
            remindAbsentPlayer(command.playerId(), command.remindedAt());
        }
    }

    /** L'initiateur annule, à toute étape ; sans effet sur une salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.CancelRoomCommand command) {
        if (status.isTerminal()) {
            return;
        }
        requireInitiator(command.playerId());
        AggregateLifecycle.apply(new RoomEvent.RoomCancelledEvent(
                roomId,
                command.playerId(),
                command.reason(),
                Set.copyOf(humanPlayerIds()),
                command.cancelledAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomPlayersLoadedCommand command) {
        if (status != RoomStatus.FETCHING_PLAYERS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomPlayersLoadedEvent(roomId, command.loadedAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomPlayedQuestionsLoadedCommand command) {
        if (status != RoomStatus.FETCHING_PLAYED_QUESTIONS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomPlayedQuestionsLoadedEvent(
                roomId,
                command.playedQuestions(),
                command.loadedAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomQuestionsLoadedCommand command) {
        if (status != RoomStatus.FETCHING_QUESTIONS) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomQuestionsLoadedEvent(
                roomId,
                command.questions(),
                command.loadedAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomTopicAvailableCommand command) {
        if (status != RoomStatus.CREATING_GAME || topicAvailable) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomTopicAvailableEvent(roomId, command.checkedAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.MarkRoomGameCreatedCommand command) {
        if (status != RoomStatus.CREATING_GAME) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomGameCreatedEvent(
                roomId,
                command.gameId(),
                command.gameCreatedAt()));
    }

    /** La partie est créée ; sans effet avant l'accusé de game ou une fois la salle terminée. */
    @CommandHandler
    public void handle(RoomCommand.CompleteRoomCommand command) {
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
                command.completedAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.FailRoomCommand command) {
        if (status.isTerminal()) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomFailedEvent(roomId, command.reason(), command.failedAt()));
    }

    /** Sans effet avant l'échéance de l'étape en cours : la deadline d'une étape passée arrive trop tôt. */
    @CommandHandler
    public void handle(RoomCommand.ExpireRoomCommand command) {
        if (status.isTerminal() || command.expiredAt().isBefore(expiresAt)) {
            return;
        }
        AggregateLifecycle.apply(new RoomEvent.RoomExpiredEvent(
                roomId,
                Set.copyOf(humanPlayerIds()),
                command.expiredAt()));
    }

    @CommandHandler
    public void handle(RoomCommand.PurgeRoomCommand command) {
        AggregateLifecycle.apply(new RoomEvent.RoomPurgedEvent(roomId, command.purgedAt()));
    }

    private void remindInvitation(PlayerIdentifier playerId, Instant remindedAt) {
        if (!initiator().getId().equals(playerId)) {
            throw new RoomProblems.RoomReminderNotAllowedProblem(roomId, playerId);
        }
        if (remindedAt.isBefore(invitationRemindableAt)) {
            throw new RoomProblems.RoomReminderCooldownProblem(roomId, invitationRemindableAt);
        }
        AggregateLifecycle.apply(reminded(playerId, invitee().getId(), RoomReminderStage.INVITATION, remindedAt));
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
            Instant remindableAt = RoomRules.nextReminderAt(RoomReminderStage.PRESENCE, lastRemindedAt);
            if (remindedAt.isBefore(remindableAt)) {
                throw new RoomProblems.RoomReminderCooldownProblem(roomId, remindableAt);
            }
        }
        AggregateLifecycle.apply(reminded(playerId, target.getId(), RoomReminderStage.PRESENCE, remindedAt));
    }

    private RoomEvent.RoomRemindedEvent reminded(PlayerIdentifier playerId,
                                                 PlayerIdentifier targetId,
                                                 RoomReminderStage stage,
                                                 Instant remindedAt) {
        return new RoomEvent.RoomRemindedEvent(
                roomId,
                playerId,
                targetId,
                stage,
                topicId,
                sourceGameId,
                expiresAt,
                remindedAt,
                RoomRules.nextReminderAt(stage, remindedAt));
    }

    // ── Validations ──

    /** Un défi, une revanche, un appariement ou un entraînement nomment leur invité, un salon partagé non. */
    private static void requireConsistentInvitee(RoomCommand.CreateRoomCommand command) {
        boolean named = command.inviteeId() != null;
        if (named != command.origin().namesInvitee()) {
            throw new RoomProblems.RoomInvalidInvitationProblem(command.roomId(), command.origin());
        }
        if (named && command.inviteeId().equals(command.initiatorId())) {
            throw new RoomProblems.RoomSelfInvitationProblem(command.roomId());
        }
    }

    private void requireInvitee(PlayerIdentifier playerId) {
        RoomParticipantEntity invitee = participantOrNull(playerId);
        boolean invited = origin.requiresAcceptance()
                && invitee != null
                && invitee.role() == RoomParticipantRole.INVITEE;
        if (!invited) {
            throw new RoomProblems.RoomNotInvitedProblem(roomId, playerId);
        }
    }

    private void requireInvitation() {
        if (status != RoomStatus.INVITED) {
            throw new RoomProblems.RoomNotInvitationProblem(roomId, status);
        }
    }

    private void requireNotInvited() {
        if (status == RoomStatus.INVITED) {
            throw new RoomProblems.RoomInvitationPendingProblem(roomId);
        }
    }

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

    private RoomParticipantEntity invitee() {
        return participants.get(1);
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
        this.status = event.status();
        this.expiresAt = event.expiresAt();
        this.invitationRemindableAt = RoomRules.nextReminderAt(RoomReminderStage.INVITATION, event.createdAt());
        participants.add(new RoomParticipantEntity(event.initiatorId(), RoomParticipantRole.INITIATOR));
        if (event.inviteeId() != null) {
            participants.add(new RoomParticipantEntity(event.inviteeId(), RoomParticipantRole.INVITEE));
        }
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomAcceptedEvent event) {
        this.status = RoomStatus.WAITING_PLAYERS;
        this.expiresAt = event.expiresAt();
    }

    @EventSourcingHandler
    public void on(RoomEvent.RoomDeclinedEvent event) {
        this.status = RoomStatus.DECLINED;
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
        if (event.stage() == RoomReminderStage.INVITATION) {
            this.invitationRemindableAt = event.remindableAt();
        } else {
            requireParticipant(event.playerId()).remind(event.remindedAt());
        }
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
