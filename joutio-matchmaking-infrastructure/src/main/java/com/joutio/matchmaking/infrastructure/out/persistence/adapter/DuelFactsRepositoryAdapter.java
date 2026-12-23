package com.joutio.matchmaking.infrastructure.out.persistence.adapter;

import com.joutio.matchmaking.application.port.out.DuelFactsRepositoryPort;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandBlockJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandBlockKey;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandGameSeatJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandOpenChallengeJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandOpenRoomJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerAccountJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerLanguageJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerPlanJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerProfileJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerRatingJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerTopicXpJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerTopicXpKey;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandTopicJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandTopicQuestionJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandBlockJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandGameSeatJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandOpenChallengeJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandOpenRoomJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerAccountJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerLanguageJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerPlanJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerProfileJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerRatingJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandPlayerTopicXpJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandTopicJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.CommandTopicQuestionJpaRepository;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** L'écriture des tables {@code cmd_*} de matchmaking, chaque ligne par son identifiant. */
@Component
@SecondaryAdapter
public class DuelFactsRepositoryAdapter implements DuelFactsRepositoryPort {

    private final CommandPlayerPlanJpaRepository plans;
    private final CommandPlayerAccountJpaRepository accounts;
    private final CommandPlayerProfileJpaRepository profiles;
    private final CommandPlayerLanguageJpaRepository languages;
    private final CommandBlockJpaRepository blocks;
    private final CommandPlayerRatingJpaRepository ratings;
    private final CommandPlayerTopicXpJpaRepository topicXp;
    private final CommandTopicJpaRepository topics;
    private final CommandTopicQuestionJpaRepository questions;
    private final CommandGameSeatJpaRepository seats;
    private final CommandOpenChallengeJpaRepository openChallenges;
    private final CommandOpenRoomJpaRepository openRooms;

    public DuelFactsRepositoryAdapter(CommandPlayerPlanJpaRepository plans,
                                      CommandPlayerAccountJpaRepository accounts,
                                      CommandPlayerProfileJpaRepository profiles,
                                      CommandPlayerLanguageJpaRepository languages,
                                      CommandBlockJpaRepository blocks,
                                      CommandPlayerRatingJpaRepository ratings,
                                      CommandPlayerTopicXpJpaRepository topicXp,
                                      CommandTopicJpaRepository topics,
                                      CommandTopicQuestionJpaRepository questions,
                                      CommandGameSeatJpaRepository seats,
                                      CommandOpenChallengeJpaRepository openChallenges,
                                      CommandOpenRoomJpaRepository openRooms) {
        this.plans = plans;
        this.accounts = accounts;
        this.profiles = profiles;
        this.languages = languages;
        this.blocks = blocks;
        this.ratings = ratings;
        this.topicXp = topicXp;
        this.topics = topics;
        this.questions = questions;
        this.seats = seats;
        this.openChallenges = openChallenges;
        this.openRooms = openRooms;
    }

    @Override
    @Transactional
    public void savePlan(PlayerIdentifier playerId, DuelPlan plan) {
        CommandPlayerPlanJpaEntity row = new CommandPlayerPlanJpaEntity();
        row.setPlayerId(playerId.value());
        row.setPlan(plan.name());
        plans.save(row);
    }

    @Override
    @Transactional
    public void suspend(PlayerIdentifier playerId, @Nullable Instant suspendedUntil) {
        CommandPlayerAccountJpaEntity row = account(playerId);
        row.setSuspended(true);
        row.setSuspendedUntil(suspendedUntil);
        accounts.save(row);
    }

    @Override
    @Transactional
    public void reinstate(PlayerIdentifier playerId) {
        CommandPlayerAccountJpaEntity row = account(playerId);
        row.setSuspended(false);
        row.setSuspendedUntil(null);
        accounts.save(row);
    }

    @Override
    @Transactional
    public void saveProfile(PlayerIdentifier playerId, PlayerName pseudonym) {
        CommandPlayerProfileJpaEntity row = new CommandPlayerProfileJpaEntity();
        row.setPlayerId(playerId.value());
        row.setPseudonym(pseudonym.value());
        profiles.save(row);
    }

    @Override
    @Transactional
    public void saveLanguage(PlayerIdentifier playerId, Language language) {
        CommandPlayerLanguageJpaEntity row = new CommandPlayerLanguageJpaEntity();
        row.setPlayerId(playerId.value());
        row.setLanguage(language.name());
        languages.save(row);
    }

    @Override
    @Transactional
    public void saveBlock(PlayerIdentifier blockerId, PlayerIdentifier blockedId) {
        CommandBlockJpaEntity row = new CommandBlockJpaEntity();
        row.setId(new CommandBlockKey(blockerId.value(), blockedId.value()));
        blocks.save(row);
    }

    @Override
    @Transactional
    public void deleteBlock(PlayerIdentifier blockerId, PlayerIdentifier blockedId) {
        blocks.deleteById(new CommandBlockKey(blockerId.value(), blockedId.value()));
    }

    @Override
    @Transactional
    public void saveRating(PlayerIdentifier playerId, Rating rating, Instant recordedAt) {
        CommandPlayerRatingJpaEntity row = ratings.findById(playerId.value()).orElseGet(() -> {
            CommandPlayerRatingJpaEntity created = new CommandPlayerRatingJpaEntity();
            created.setPlayerId(playerId.value());
            return created;
        });
        if (row.getRecordedAt() != null && row.getRecordedAt().isAfter(recordedAt)) {
            return;
        }
        row.setRating(rating.value());
        row.setRecordedAt(recordedAt);
        ratings.save(row);
    }

    @Override
    @Transactional
    public void saveTopicXp(PlayerIdentifier playerId, TopicIdentifier topicId, GameIdentifier gameId, TopicXp xp) {
        CommandPlayerTopicXpJpaEntity row = new CommandPlayerTopicXpJpaEntity();
        row.setId(new CommandPlayerTopicXpKey(playerId.value(), topicId.value(), gameId.value()));
        row.setXp(xp.value());
        topicXp.save(row);
    }

    @Override
    @Transactional
    public void saveTopic(TopicIdentifier topicId, boolean published) {
        CommandTopicJpaEntity row = new CommandTopicJpaEntity();
        row.setTopicId(topicId.value());
        row.setPublished(published);
        topics.save(row);
    }

    @Override
    @Transactional
    public void deleteTopic(TopicIdentifier topicId) {
        topics.deleteById(topicId.value());
    }

    @Override
    @Transactional
    public void saveQuestion(QuestionIdentifier questionId, TopicIdentifier topicId, Set<Language> questionLanguages) {
        CommandTopicQuestionJpaEntity row = new CommandTopicQuestionJpaEntity();
        row.setQuestionId(questionId.value());
        row.setTopicId(topicId.value());
        row.setLanguages(questionLanguages.stream().map(Language::name).collect(Collectors.toSet()));
        row.setApproved(false);
        questions.save(row);
    }

    @Override
    @Transactional
    public void addQuestionLanguage(QuestionIdentifier questionId, Language language) {
        questions.findById(questionId.value()).ifPresent(row -> {
            Set<String> updated = new HashSet<>(row.getLanguages());
            updated.add(language.name());
            row.setLanguages(updated);
            questions.save(row);
        });
    }

    @Override
    @Transactional
    public void saveQuestionApproval(QuestionIdentifier questionId, boolean approved) {
        questions.findById(questionId.value()).ifPresent(row -> {
            row.setApproved(approved);
            questions.save(row);
        });
    }

    @Override
    @Transactional
    public void deleteQuestion(QuestionIdentifier questionId) {
        questions.deleteById(questionId.value());
    }

    @Override
    @Transactional
    public void saveGameSeats(GameIdentifier gameId,
                              PlayerIdentifier player1Id,
                              PlayerIdentifier player2Id,
                              boolean player2Bot) {
        CommandGameSeatJpaEntity row = new CommandGameSeatJpaEntity();
        row.setGameId(gameId.value());
        row.setPlayer1Id(player1Id.value());
        row.setPlayer2Id(player2Id.value());
        row.setPlayer2Bot(player2Bot);
        seats.save(row);
    }

    @Override
    @Transactional
    public void saveOpenChallenge(PendingChallenge challenge) {
        CommandOpenChallengeJpaEntity row = new CommandOpenChallengeJpaEntity();
        row.setChallengeId(challenge.challengeId().value());
        row.setChallengerId(challenge.challengerId().value());
        row.setOpponentId(challenge.opponentId().value());
        row.setTopicId(challenge.topicId().value());
        openChallenges.save(row);
    }

    @Override
    @Transactional
    public void deleteOpenChallenge(ChallengeIdentifier challengeId) {
        openChallenges.deleteById(challengeId.value());
    }

    @Override
    @Transactional
    public void saveOpenRoom(PlayerIdentifier initiatorId, OpenRoom room) {
        CommandOpenRoomJpaEntity row = new CommandOpenRoomJpaEntity();
        row.setRoomId(room.roomId().value());
        row.setInitiatorId(initiatorId.value());
        row.setTopicId(room.topicId().value());
        row.setOrigin(room.origin().name());
        openRooms.save(row);
    }

    @Override
    @Transactional
    public void deleteOpenRoom(RoomIdentifier roomId) {
        openRooms.deleteById(roomId.value());
    }

    @Override
    @Transactional
    public void forget(PlayerIdentifier playerId) {
        String id = playerId.value();
        plans.deleteById(id);
        profiles.deleteById(id);
        languages.deleteById(id);
        blocks.deleteByIdBlockerId(id);
        blocks.deleteByIdBlockedId(id);
        ratings.deleteById(id);
        topicXp.deleteByIdPlayerId(id);
        seats.deleteByPlayer1IdOrPlayer2Id(id, id);
        CommandPlayerAccountJpaEntity row = account(playerId);
        row.setDeleted(true);
        row.setSuspended(false);
        row.setSuspendedUntil(null);
        accounts.save(row);
    }

    private CommandPlayerAccountJpaEntity account(PlayerIdentifier playerId) {
        return accounts.findById(playerId.value()).orElseGet(() -> {
            CommandPlayerAccountJpaEntity created = new CommandPlayerAccountJpaEntity();
            created.setPlayerId(playerId.value());
            return created;
        });
    }
}
