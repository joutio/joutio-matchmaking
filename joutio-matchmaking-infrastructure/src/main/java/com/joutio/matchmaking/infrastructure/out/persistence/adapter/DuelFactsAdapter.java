package com.joutio.matchmaking.infrastructure.out.persistence.adapter;

import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BlockRelations;
import com.joutio.matchmaking.domain.model.DuelAccount;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.OpenRooms;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PendingChallenges;
import com.joutio.matchmaking.domain.model.PlayableTopic;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RematchSource;
import com.joutio.matchmaking.domain.model.RoomOrigin;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandBlockJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerAccountJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.CommandPlayerTopicXpJpaEntity;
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
import com.joutio.player.domain.model.PlayerSettingsRules;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** La lecture des tables {@code cmd_*} de matchmaking : des faits, sans règle. */
@Component
@SecondaryAdapter
public class DuelFactsAdapter implements DuelFactsPort {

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

    public DuelFactsAdapter(CommandPlayerPlanJpaRepository plans,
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
    @Transactional(readOnly = true)
    public DuelPlan planOf(PlayerIdentifier playerId) {
        return plans.findById(playerId.value())
                .map(row -> DuelPlan.valueOf(row.getPlan()))
                .orElse(DuelPlan.FREE);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DuelAccount> accountOf(PlayerIdentifier playerId) {
        Optional<CommandPlayerAccountJpaEntity> account = accounts.findById(playerId.value());
        boolean deleted = account.map(CommandPlayerAccountJpaEntity::isDeleted).orElse(false);
        if (!deleted && !profiles.existsById(playerId.value())) {
            return Optional.empty();
        }
        return Optional.of(account
                .map(row -> new DuelAccount(playerId, row.isDeleted(), row.isSuspended(), row.getSuspendedUntil()))
                .orElse(DuelAccount.active(playerId)));
    }

    @Override
    @Transactional(readOnly = true)
    public BlockRelations blockRelationsOf(PlayerIdentifier playerId) {
        Set<PlayerIdentifier> related = new HashSet<>();
        for (CommandBlockJpaEntity block : blocks.findByIdBlockerIdOrIdBlockedId(playerId.value(), playerId.value())) {
            String other = block.getId().blockerId();
            if (other.equals(playerId.value())) {
                other = block.getId().blockedId();
            }
            related.add(new PlayerIdentifier(other));
        }
        return new BlockRelations(related);
    }

    @Override
    @Transactional(readOnly = true)
    public PlayableTopic topicOf(TopicIdentifier topicId) {
        boolean published = topics.findById(topicId.value())
                .map(row -> row.isPublished())
                .orElse(false);
        return new PlayableTopic(topicId, published);
    }

    @Override
    @Transactional(readOnly = true)
    public TopicLanguageCoverage coverageOf(TopicIdentifier topicId) {
        List<Set<Language>> approved = questions.findByTopicIdAndApprovedTrue(topicId.value())
                .stream()
                .map(row -> row.getLanguages().stream().map(Language::valueOf).collect(Collectors.toSet()))
                .toList();
        return TopicLanguageCoverage.of(approved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RematchSource> rematchSourceOf(GameIdentifier gameId) {
        return seats.findById(gameId.value()).map(row -> {
            Set<PlayerIdentifier> humans = new HashSet<>();
            humans.add(new PlayerIdentifier(row.getPlayer1Id()));
            if (!row.isPlayer2Bot()) {
                humans.add(new PlayerIdentifier(row.getPlayer2Id()));
            }
            return new RematchSource(gameId, humans, row.isPlayer2Bot());
        });
    }

    @Override
    @Transactional(readOnly = true)
    public PendingChallenges pendingChallengesOf(PlayerIdentifier playerId) {
        return new PendingChallenges(openChallenges.findByChallengerIdOrOpponentId(playerId.value(), playerId.value())
                .stream()
                .map(row -> new PendingChallenge(
                        new ChallengeIdentifier(row.getChallengeId()),
                        new PlayerIdentifier(row.getChallengerId()),
                        new PlayerIdentifier(row.getOpponentId()),
                        new TopicIdentifier(row.getTopicId())))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OpenRooms openRoomsOf(PlayerIdentifier initiatorId) {
        return new OpenRooms(openRooms.findByInitiatorId(initiatorId.value())
                .stream()
                .map(row -> new OpenRoom(
                        new RoomIdentifier(row.getRoomId()),
                        new TopicIdentifier(row.getTopicId()),
                        RoomOrigin.valueOf(row.getOrigin())))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlayerSnapshot> snapshotOf(PlayerIdentifier playerId, TopicIdentifier topicId) {
        return profiles.findById(playerId.value()).map(profile -> {
            int xp = topicXp.findByIdPlayerIdAndIdTopicId(playerId.value(), topicId.value())
                    .stream()
                    .mapToInt(CommandPlayerTopicXpJpaEntity::getXp)
                    .sum();
            return new PlayerSnapshot(
                    new PlayerName(profile.getPseudonym()),
                    languageOf(playerId),
                    new TopicXp(xp),
                    ratingOf(playerId).orElse(null));
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rating> ratingOf(PlayerIdentifier playerId) {
        return ratings.findById(playerId.value()).map(row -> new Rating(row.getRating()));
    }

    @Override
    @Transactional(readOnly = true)
    public Language languageOf(PlayerIdentifier playerId) {
        return languages.findById(playerId.value())
                .map(row -> Language.valueOf(row.getLanguage()))
                .orElse(PlayerSettingsRules.DEFAULT_LANGUAGE);
    }
}
