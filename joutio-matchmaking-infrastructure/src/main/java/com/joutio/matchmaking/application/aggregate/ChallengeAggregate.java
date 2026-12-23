package com.joutio.matchmaking.application.aggregate;

import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.application.saga.Deadline;
import com.joutio.matchmaking.domain.command.ChallengeCommand;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.exception.ChallengeProblems;
import com.joutio.matchmaking.domain.exception.DuelProblems;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.ChallengeRules;
import com.joutio.matchmaking.domain.model.ChallengeStatus;
import com.joutio.matchmaking.domain.model.PendingChallenges;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventhandling.GenericEventMessage;
import org.axonframework.deadline.DeadlineManager;
import org.axonframework.deadline.annotation.DeadlineHandler;
import org.axonframework.eventhandling.Timestamp;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * Un défi nominatif, ou une revanche depuis une partie terminée : le lanceur l'envoie, l'adversaire l'accepte ou le
 * refuse avant son échéance. Accepté, il attend que {@code ChallengeRoomSaga} ouvre le salon des deux joueurs, puis
 * enregistre ce salon, ou échoue s'il n'a pas pu être ouvert.
 *
 * <p>L'envoi est jugé sur les faits recopiés côté commande ({@link DuelFactsPort}) : adversaire connu, ni supprimé ni
 * suspendu, sujet publié, aucun blocage, revanche valide, aucun défi en attente entre eux sur ce sujet, quota du plan.
 * L'échéance et la purge après rétention sont des deadlines de l'agrégat ; {@code ChallengeSweepService} rattrape
 * celles perdues avec leur pod.
 */
@Aggregate
public class ChallengeAggregate implements AggregateRoot<ChallengeAggregate, ChallengeIdentifier> {

    @AggregateIdentifier
    private ChallengeIdentifier challengeId;
    private PlayerIdentifier challengerId;
    private PlayerIdentifier opponentId;
    private TopicIdentifier topicId;
    private @Nullable GameIdentifier sourceGameId;
    private ChallengeStatus status;
    private Instant expiresAt;
    private Instant remindableAt;

    protected ChallengeAggregate() {
    }

    @Override
    public ChallengeIdentifier getId() {
        return challengeId;
    }

    @CommandHandler
    public ChallengeAggregate(ChallengeCommand.IssueChallengeCommand command,
                              DuelFactsPort facts,
                              DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        PlayerIdentifier challenger = command.challengerId();
        PlayerIdentifier opponent = command.opponentId();
        if (challenger.equals(opponent)) {
            throw new ChallengeProblems.SelfChallengeProblem(challenger);
        }
        facts.accountOf(opponent)
                .orElseThrow(() -> new DuelProblems.PlayerNotFoundProblem(opponent))
                .requireChallengeable(now);
        facts.topicOf(command.topicId()).requirePlayable();
        facts.blockRelationsOf(challenger).requireNotBlockedWith(opponent);
        GameIdentifier source = command.sourceGameId();
        if (source != null) {
            facts.rematchSourceOf(source)
                    .orElseThrow(() -> new ChallengeProblems.RematchSourceNotFoundProblem(source))
                    .requireRematch(challenger, opponent);
        }
        PendingChallenges pending = facts.pendingChallengesOf(challenger);
        pending.requireNonePending(challenger, opponent, command.topicId());
        pending.requireQuota(challenger, facts.planOf(challenger));

        Instant expiry = ChallengeRules.expiryAt(source, now);
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeIssuedEvent(
                command.challengeId(),
                challenger,
                opponent,
                command.topicId(),
                source,
                expiry,
                now));
        deadlines.schedule(expiry, Deadline.CHALLENGE_EXPIRY);
    }

    /**
     * L'adversaire accepte : plus d'échéance de réponse, le salon se prépare ({@code ChallengeRoomSaga}). Déjà
     * accepté, salon ouvert ou non : sans effet.
     */
    @CommandHandler
    public void handle(ChallengeCommand.AcceptChallengeCommand command, DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        requireOpponent(command.playerId());
        if (status == ChallengeStatus.ACCEPTED || status == ChallengeStatus.ROOM_OPENED) {
            return;
        }
        requirePending();
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeAcceptedEvent(
                challengeId,
                challengerId,
                opponentId,
                topicId,
                sourceGameId,
                now));
        deadlines.cancelAllWithinScope(Deadline.CHALLENGE_EXPIRY);
    }

    /** Le salon du défi accepté existe ; sans effet sur un défi qui ne l'attend plus. */
    @CommandHandler
    public void handle(ChallengeCommand.OpenChallengeRoomCommand command, DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != ChallengeStatus.ACCEPTED) {
            return;
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeRoomOpenedEvent(
                challengeId,
                challengerId,
                opponentId,
                topicId,
                command.roomId(),
                now));
        settle(deadlines);
    }

    /** Le salon n'a pas été créé à temps ; sans effet sur un défi qui ne l'attend plus. */
    @CommandHandler
    public void handle(ChallengeCommand.FailChallengeCommand command, DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        if (status != ChallengeStatus.ACCEPTED) {
            return;
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeFailedEvent(challengeId, challengerId, opponentId, now));
        settle(deadlines);
    }

    /** L'adversaire refuse ; sans effet s'il a déjà refusé. */
    @CommandHandler
    public void handle(ChallengeCommand.DeclineChallengeCommand command, DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        requireOpponent(command.playerId());
        if (status == ChallengeStatus.DECLINED) {
            return;
        }
        requirePending();
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeDeclinedEvent(
                challengeId,
                challengerId,
                opponentId,
                topicId,
                now));
        settle(deadlines);
    }

    /** Le lanceur renvoie son défi ; sans effet une fois le défi résolu. */
    @CommandHandler
    public void handle(ChallengeCommand.RemindChallengeCommand command) {
        Instant now = GenericEventMessage.clock.instant();
        requireChallenger(command.playerId());
        if (status != ChallengeStatus.PENDING) {
            return;
        }
        if (now.isBefore(remindableAt)) {
            throw new ChallengeProblems.ChallengeReminderCooldownProblem(challengeId, remindableAt);
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeRemindedEvent(
                challengeId,
                challengerId,
                opponentId,
                topicId,
                sourceGameId,
                expiresAt,
                now,
                ChallengeRules.nextReminderAt(now)));
    }

    /** Annulation au nom du lanceur ; sans effet une fois le défi résolu. */
    @CommandHandler
    public void handle(ChallengeCommand.CancelChallengeCommand command, DeadlineManager deadlines) {
        Instant now = GenericEventMessage.clock.instant();
        requireChallenger(command.playerId());
        if (status != ChallengeStatus.PENDING) {
            return;
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeCancelledEvent(
                challengeId,
                challengerId,
                opponentId,
                command.reason(),
                now));
        settle(deadlines);
    }

    /** Balayeur : sans effet avant l'échéance ou une fois le défi résolu. */
    @CommandHandler
    public void handle(ChallengeCommand.ExpireChallengeCommand command, DeadlineManager deadlines) {
        expire(GenericEventMessage.clock.instant(), deadlines);
    }

    /** Balayeur : seul un défi résolu se purge. */
    @CommandHandler
    public void handle(ChallengeCommand.PurgeChallengeCommand command) {
        purge(GenericEventMessage.clock.instant());
    }

    /** Le message d'une deadline est daté de son déclenchement. */
    @DeadlineHandler(deadlineName = Deadline.CHALLENGE_EXPIRY)
    void onExpiry(@Timestamp Instant expiredAt, DeadlineManager deadlines) {
        expire(expiredAt, deadlines);
    }

    @DeadlineHandler(deadlineName = Deadline.CHALLENGE_PURGE)
    void onPurge(@Timestamp Instant purgedAt) {
        purge(purgedAt);
    }

    private void expire(Instant at, DeadlineManager deadlines) {
        if (status != ChallengeStatus.PENDING || at.isBefore(expiresAt)) {
            return;
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengeExpiredEvent(challengeId, challengerId, opponentId, at));
        settle(deadlines);
    }

    private void purge(Instant at) {
        if (!status.isTerminal()) {
            return;
        }
        AggregateLifecycle.apply(new ChallengeEvent.ChallengePurgedEvent(challengeId, challengerId, opponentId, at));
    }

    /** Le défi est résolu : plus d'échéance, purge après la rétention. */
    private static void settle(DeadlineManager deadlines) {
        deadlines.cancelAllWithinScope(Deadline.CHALLENGE_EXPIRY);
        deadlines.schedule(Deadline.CHALLENGE_RETENTION, Deadline.CHALLENGE_PURGE);
    }

    private void requireOpponent(PlayerIdentifier playerId) {
        if (!opponentId.equals(playerId)) {
            throw new ChallengeProblems.ChallengeNotAllowedProblem(challengeId, playerId);
        }
    }

    private void requireChallenger(PlayerIdentifier playerId) {
        if (!challengerId.equals(playerId)) {
            throw new ChallengeProblems.ChallengeNotAllowedProblem(challengeId, playerId);
        }
    }

    private void requirePending() {
        if (status != ChallengeStatus.PENDING) {
            throw new ChallengeProblems.ChallengeNotPendingProblem(challengeId, status);
        }
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeIssuedEvent event) {
        this.challengeId = event.challengeId();
        this.challengerId = event.challengerId();
        this.opponentId = event.opponentId();
        this.topicId = event.topicId();
        this.sourceGameId = event.sourceGameId();
        this.status = ChallengeStatus.PENDING;
        this.expiresAt = event.expiresAt();
        this.remindableAt = ChallengeRules.nextReminderAt(event.issuedAt());
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeAcceptedEvent event) {
        this.status = ChallengeStatus.ACCEPTED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeRoomOpenedEvent event) {
        this.status = ChallengeStatus.ROOM_OPENED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeFailedEvent event) {
        this.status = ChallengeStatus.FAILED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeDeclinedEvent event) {
        this.status = ChallengeStatus.DECLINED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeRemindedEvent event) {
        this.remindableAt = event.remindableAt();
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeCancelledEvent event) {
        this.status = ChallengeStatus.CANCELLED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengeExpiredEvent event) {
        this.status = ChallengeStatus.EXPIRED;
    }

    @EventSourcingHandler
    public void on(ChallengeEvent.ChallengePurgedEvent event) {
        AggregateLifecycle.markDeleted();
    }
}
