package com.joutio.matchmaking.application.projection;

import com.joutio.game.domain.event.GameEvent;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.identity.domain.event.UserEvent;
import com.joutio.identity.domain.identifier.UserIdentifier;
import com.joutio.matchmaking.application.port.out.DuelFactsRepositoryPort;
import com.joutio.matchmaking.domain.event.ChallengeEvent;
import com.joutio.matchmaking.domain.event.RoomEvent;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.player.domain.event.PlayerBlockEvent;
import com.joutio.player.domain.event.PlayerProfileEvent;
import com.joutio.player.domain.event.PlayerSettingsEvent;
import com.joutio.progression.domain.event.DuelProgressEvent;
import com.joutio.progression.domain.event.TopicProgressEvent;
import com.joutio.theme.domain.event.QuestionEvent;
import com.joutio.theme.domain.event.TopicEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * La mini-projection côté commande des duels ({@code cmd_*}), lue par {@code DuelFactsPort}, jamais par un
 * {@code @QueryHandler}. Groupe dédié, rejouable, avec son propre token ; seule source de ses tables. Une ligne par
 * fait, enregistrée par son identifiant : un rejeu redonne le même état.
 */
@Component
@ProcessingGroup("matchmaking-command-duel")
public class DuelFactsProjector {

    private final DuelFactsRepositoryPort facts;

    public DuelFactsProjector(DuelFactsRepositoryPort facts) {
        this.facts = facts;
    }

    // ── identity : plan et compte ──

    @EventHandler
    @Transactional
    public void on(UserEvent.UserPremiumGrantedEvent event) {
        facts.savePlan(playerOf(event.userId()), DuelPlan.PREMIUM);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserPremiumRevokedEvent event) {
        facts.savePlan(playerOf(event.userId()), DuelPlan.FREE);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserPremiumExpiredEvent event) {
        facts.savePlan(playerOf(event.userId()), DuelPlan.FREE);
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserSuspendedEvent event) {
        facts.suspend(playerOf(event.userId()), event.suspendedUntil());
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserReinstatedEvent event) {
        facts.reinstate(playerOf(event.userId()));
    }

    @EventHandler
    @Transactional
    public void on(UserEvent.UserAccountDeletedEvent event) {
        facts.forget(playerOf(event.userId()));
    }

    // ── player : profil, langue, blocages ──

    @EventHandler
    @Transactional
    public void on(PlayerProfileEvent.PlayerProfileCreatedEvent event) {
        facts.saveProfile(new PlayerIdentifier(event.playerId().value()), new PlayerName(event.pseudonym().value()));
    }

    @EventHandler
    @Transactional
    public void on(PlayerProfileEvent.PlayerPseudonymUpdatedEvent event) {
        facts.saveProfile(new PlayerIdentifier(event.playerId().value()), new PlayerName(event.pseudonym().value()));
    }

    @EventHandler
    @Transactional
    public void on(PlayerSettingsEvent.PlayerLanguageUpdatedEvent event) {
        facts.saveLanguage(new PlayerIdentifier(event.playerId().value()), event.language());
    }

    @EventHandler
    @Transactional
    public void on(PlayerBlockEvent.PlayerBlockedEvent event) {
        facts.saveBlock(new PlayerIdentifier(event.blockerId().value()), new PlayerIdentifier(event.blockedId().value()));
    }

    @EventHandler
    @Transactional
    public void on(PlayerBlockEvent.PlayerUnblockedEvent event) {
        facts.deleteBlock(new PlayerIdentifier(event.blockerId().value()),
                new PlayerIdentifier(event.blockedId().value()));
    }

    // ── progression : Elo et XP par sujet ──

    @EventHandler
    @Transactional
    public void on(DuelProgressEvent.DuelRecordedEvent event) {
        facts.saveRating(new PlayerIdentifier(event.playerId().value()),
                Rating.fromElo(event.ratingAfter().value()),
                event.recordedAt());
    }

    @EventHandler
    @Transactional
    public void on(TopicProgressEvent.TopicXpAwardedEvent event) {
        facts.saveTopicXp(new PlayerIdentifier(event.playerId().value()),
                new TopicIdentifier(event.topicId().value()),
                new GameIdentifier(event.gameId().value()),
                new TopicXp(event.xp().value()));
    }

    // ── theme : sujets publiés et questions approuvées ──

    @EventHandler
    @Transactional
    public void on(TopicEvent.TopicCreatedEvent event) {
        facts.saveTopic(topicOf(event.topicId()), false);
    }

    @EventHandler
    @Transactional
    public void on(TopicEvent.TopicPublishedEvent event) {
        facts.saveTopic(topicOf(event.topicId()), true);
    }

    @EventHandler
    @Transactional
    public void on(TopicEvent.TopicUnpublishedEvent event) {
        facts.saveTopic(topicOf(event.topicId()), false);
    }

    @EventHandler
    @Transactional
    public void on(TopicEvent.TopicClosedEvent event) {
        facts.saveTopic(topicOf(event.topicId()), false);
    }

    @EventHandler
    @Transactional
    public void on(TopicEvent.TopicDeletedEvent event) {
        facts.deleteTopic(topicOf(event.topicId()));
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionCreatedEvent event) {
        facts.saveQuestion(questionOf(event.questionId()), topicOf(event.topicId()), event.contents().languages());
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionContentUpdatedEvent event) {
        facts.addQuestionLanguage(questionOf(event.questionId()), event.content().language());
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionApprovedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), true);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionReinstatedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), true);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionRejectedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), false);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionResubmittedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), false);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionSuspendedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), false);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionArchivedEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), false);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionRestoredEvent event) {
        facts.saveQuestionApproval(questionOf(event.questionId()), false);
    }

    @EventHandler
    @Transactional
    public void on(QuestionEvent.QuestionDeletedEvent event) {
        facts.deleteQuestion(questionOf(event.questionId()));
    }

    // ── game : sièges des parties, pour les revanches ──

    @EventHandler
    @Transactional
    public void on(GameEvent.GameCreatedEvent event) {
        facts.saveGameSeats(new GameIdentifier(event.gameId().value()),
                new PlayerIdentifier(event.player1Id().value()),
                new PlayerIdentifier(event.player2Id().value()),
                event.player2Type() == PlayerType.BOT);
    }

    // ── matchmaking : défis en attente et salons ouverts ──

    @EventHandler
    @Transactional
    public void on(ChallengeEvent.ChallengeIssuedEvent event) {
        facts.saveOpenChallenge(new PendingChallenge(event.challengeId(), event.challengerId(), event.opponentId(),
                event.topicId()));
    }

    /** Toute réponse, annulation ou expiration met fin à l'attente. */
    @EventHandler
    @Transactional
    public void on(ChallengeEvent event) {
        if (!(event instanceof ChallengeEvent.ChallengeRemindedEvent)) {
            facts.deleteOpenChallenge(event.challengeId());
        }
    }

    /** Seuls les salons partagés et bot comptent dans un quota. */
    @EventHandler
    @Transactional
    public void on(RoomEvent.RoomCreatedEvent event) {
        if (event.origin() == RoomOrigin.SHARED || event.origin() == RoomOrigin.BOT) {
            facts.saveOpenRoom(event.initiatorId(), new OpenRoom(event.roomId(), event.topicId(), event.origin()));
        }
    }

    /** Une salle n'attend plus ses joueurs dès qu'ils sont réunis, ou à sa fin. */
    @EventHandler
    @Transactional
    public void on(RoomEvent event) {
        switch (event) {
            case RoomEvent.RoomAllPlayersPresentEvent _, RoomEvent.RoomCancelledEvent _,
                 RoomEvent.RoomExpiredEvent _, RoomEvent.RoomFailedEvent _, RoomEvent.RoomCompletedEvent _,
                 RoomEvent.RoomPurgedEvent _ -> facts.deleteOpenRoom(event.roomId());
            default -> {
            }
        }
    }

    private static PlayerIdentifier playerOf(UserIdentifier userId) {
        return new PlayerIdentifier(userId.value());
    }

    private static TopicIdentifier topicOf(com.joutio.theme.domain.identifier.TopicIdentifier topicId) {
        return new TopicIdentifier(topicId.value());
    }

    private static QuestionIdentifier questionOf(com.joutio.theme.domain.identifier.QuestionIdentifier questionId) {
        return new QuestionIdentifier(questionId.value());
    }
}
