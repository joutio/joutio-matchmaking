package com.joutio.matchmaking;

import com.joutio.matchmaking.application.port.out.DuelFactsPort;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BlockRelations;
import com.joutio.matchmaking.domain.model.DuelAccount;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.OpenRooms;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PendingChallenges;
import com.joutio.matchmaking.domain.model.PlayableTopic;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RematchSource;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.domain.model.i18n.Language;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Les faits recopiés côté commande, tenus en mémoire par chaque test : tout sujet est publié sauf mention contraire. */
public final class FakeDuelFacts implements DuelFactsPort {

    public final Map<PlayerIdentifier, DuelPlan> plans = new HashMap<>();
    public final Map<PlayerIdentifier, DuelAccount> accounts = new HashMap<>();
    public final Map<PlayerIdentifier, PlayerSnapshot> snapshots = new HashMap<>();
    public final Set<Set<PlayerIdentifier>> blocks = new HashSet<>();
    public final Set<TopicIdentifier> unpublished = new HashSet<>();
    public final Map<TopicIdentifier, TopicLanguageCoverage> coverages = new HashMap<>();
    public final Map<GameIdentifier, RematchSource> games = new HashMap<>();
    public final List<PendingChallenge> pending = new ArrayList<>();
    public final Map<PlayerIdentifier, List<OpenRoom>> openRooms = new HashMap<>();

    /** Un joueur connu, actif, avec son instantané. */
    public FakeDuelFacts player(PlayerIdentifier playerId, PlayerSnapshot snapshot) {
        accounts.put(playerId, DuelAccount.active(playerId));
        snapshots.put(playerId, snapshot);
        return this;
    }

    public FakeDuelFacts block(PlayerIdentifier one, PlayerIdentifier other) {
        blocks.add(Set.of(one, other));
        return this;
    }

    @Override
    public DuelPlan planOf(PlayerIdentifier playerId) {
        return plans.getOrDefault(playerId, DuelPlan.FREE);
    }

    @Override
    public Optional<DuelAccount> accountOf(PlayerIdentifier playerId) {
        return Optional.ofNullable(accounts.get(playerId));
    }

    @Override
    public BlockRelations blockRelationsOf(PlayerIdentifier playerId) {
        Set<PlayerIdentifier> related = new HashSet<>();
        for (Set<PlayerIdentifier> pair : blocks) {
            if (pair.contains(playerId)) {
                pair.stream().filter(other -> !other.equals(playerId)).forEach(related::add);
            }
        }
        return new BlockRelations(related);
    }

    @Override
    public PlayableTopic topicOf(TopicIdentifier topicId) {
        return new PlayableTopic(topicId, !unpublished.contains(topicId));
    }

    @Override
    public TopicLanguageCoverage coverageOf(TopicIdentifier topicId) {
        return coverages.getOrDefault(topicId, TopicLanguageCoverage.empty());
    }

    @Override
    public Optional<RematchSource> rematchSourceOf(GameIdentifier gameId) {
        return Optional.ofNullable(games.get(gameId));
    }

    @Override
    public PendingChallenges pendingChallengesOf(PlayerIdentifier playerId) {
        return new PendingChallenges(pending.stream()
                .filter(challenge -> challenge.challengerId().equals(playerId)
                        || challenge.opponentId().equals(playerId))
                .toList());
    }

    @Override
    public OpenRooms openRoomsOf(PlayerIdentifier initiatorId) {
        return new OpenRooms(openRooms.getOrDefault(initiatorId, List.of()));
    }

    @Override
    public Optional<PlayerSnapshot> snapshotOf(PlayerIdentifier playerId, TopicIdentifier topicId) {
        return Optional.ofNullable(snapshots.get(playerId));
    }

    @Override
    public Optional<Rating> ratingOf(PlayerIdentifier playerId) {
        return Optional.ofNullable(snapshots.get(playerId)).map(PlayerSnapshot::rating);
    }

    @Override
    public Language languageOf(PlayerIdentifier playerId) {
        return Optional.ofNullable(snapshots.get(playerId)).map(PlayerSnapshot::language).orElse(Language.FR);
    }
}
