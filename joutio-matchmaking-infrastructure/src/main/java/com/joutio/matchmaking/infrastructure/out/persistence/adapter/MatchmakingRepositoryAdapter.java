package com.joutio.matchmaking.infrastructure.out.persistence.adapter;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCandidate;
import com.joutio.matchmaking.domain.model.MatchmakingRules;
import com.joutio.matchmaking.domain.model.MatchmakingStatus;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.port.out.MatchmakingPoolPort;
import com.joutio.matchmaking.domain.port.out.MatchmakingRepositoryPort;
import com.joutio.matchmaking.domain.query.Matchmaking;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingClaimJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingJpaEntity;
import com.joutio.matchmaking.infrastructure.out.persistence.mapper.MatchmakingJpaEntityMapper;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.MatchmakingClaimJpaRepository;
import com.joutio.matchmaking.infrastructure.out.persistence.repository.MatchmakingJpaRepository;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Les recherches servies et le pool d'appariement : les recherches {@code SEARCHING} non réservées. */
@Component
@SecondaryAdapter
public class MatchmakingRepositoryAdapter implements MatchmakingRepositoryPort, MatchmakingPoolPort {

    private final MatchmakingJpaRepository matchmakings;
    private final MatchmakingClaimJpaRepository claims;
    private final TransactionTemplate claimTransaction;
    private final Clock clock;

    public MatchmakingRepositoryAdapter(MatchmakingJpaRepository matchmakings,
                                        MatchmakingClaimJpaRepository claims,
                                        PlatformTransactionManager transactionManager,
                                        Clock clock) {
        this.matchmakings = matchmakings;
        this.claims = claims;
        this.claimTransaction = new TransactionTemplate(transactionManager);
        this.claimTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchmakingCandidate> candidates(TopicIdentifier topicId,
                                                 Rating rating,
                                                 PlayerIdentifier excludedPlayerId,
                                                 int limit) {
        List<MatchmakingJpaEntity> searching = matchmakings.findByTopicIdAndStatusAndPlayerIdNotAndRatingBetween(
                topicId.value(),
                MatchmakingStatus.SEARCHING,
                excludedPlayerId.value(),
                rating.value() - MatchmakingRules.RATING_WINDOW,
                rating.value() + MatchmakingRules.RATING_WINDOW);
        Set<String> claimed = new HashSet<>();
        List<String> searchingIds = new ArrayList<>();
        for (MatchmakingJpaEntity entity : searching) {
            searchingIds.add(entity.getMatchmakingId());
        }
        for (MatchmakingClaimJpaEntity claim : claims.findAllById(searchingIds)) {
            claimed.add(claim.getMatchmakingId());
        }
        List<MatchmakingJpaEntity> free = new ArrayList<>();
        for (MatchmakingJpaEntity entity : searching) {
            if (!claimed.contains(entity.getMatchmakingId())) {
                free.add(entity);
            }
        }
        free.sort(Comparator
                .comparingInt((MatchmakingJpaEntity entity) -> new Rating(entity.getRating()).distanceTo(rating))
                .thenComparing(MatchmakingJpaEntity::getCreatedAt));
        List<MatchmakingCandidate> candidates = new ArrayList<>();
        for (MatchmakingJpaEntity entity : free.subList(0, Math.min(limit, free.size()))) {
            candidates.add(MatchmakingJpaEntityMapper.toCandidate(entity));
        }
        return candidates;
    }

    /**
     * Les deux réservations dans leur propre transaction : si l'une est déjà prise, aucune n'est gardée et la paire reste
     * libre pour un autre appariement.
     */
    @Override
    public boolean claimPair(MatchmakingIdentifier matchmakingId, MatchmakingIdentifier candidateMatchmakingId) {
        Instant claimedAt = clock.instant();
        try {
            claimTransaction.executeWithoutResult(status -> {
                claims.saveAndFlush(claim(matchmakingId, claimedAt));
                claims.saveAndFlush(claim(candidateMatchmakingId, claimedAt));
            });
            return true;
        } catch (DataIntegrityViolationException alreadyClaimed) {
            return false;
        }
    }

    private static MatchmakingClaimJpaEntity claim(MatchmakingIdentifier matchmakingId, Instant claimedAt) {
        MatchmakingClaimJpaEntity claim = new MatchmakingClaimJpaEntity();
        claim.setMatchmakingId(matchmakingId.value());
        claim.setClaimedAt(claimedAt);
        return claim;
    }

    @Override
    @Transactional
    public void save(Matchmaking matchmaking) {
        matchmakings.save(MatchmakingJpaEntityMapper.toEntity(matchmaking));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Matchmaking> findById(MatchmakingIdentifier matchmakingId) {
        return matchmakings.findById(matchmakingId.value()).map(MatchmakingJpaEntityMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Matchmaking> findSearchingByPlayer(PlayerIdentifier playerId) {
        List<Matchmaking> searching = new ArrayList<>();
        for (MatchmakingJpaEntity entity : matchmakings.findByPlayerIdAndStatus(
                playerId.value(),
                MatchmakingStatus.SEARCHING)) {
            searching.add(MatchmakingJpaEntityMapper.toDomain(entity));
        }
        return searching;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchmakingIdentifier> findSearchingExpiredBefore(Instant before) {
        return idsOf(matchmakings.findByStatusAndDeadlineAtBefore(MatchmakingStatus.SEARCHING, before));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatchmakingIdentifier> findTerminalUpdatedBefore(Instant before) {
        return idsOf(matchmakings.findByStatusNotAndUpdatedAtBefore(MatchmakingStatus.SEARCHING, before));
    }

    /** Une réservation est toujours « nouvelle » ({@code Persistable}) : elle s'efface par lot, pas par entité. */
    @Override
    @Transactional
    public void deleteById(MatchmakingIdentifier matchmakingId) {
        matchmakings.deleteById(matchmakingId.value());
        claims.deleteAllByIdInBatch(List.of(matchmakingId.value()));
    }

    private static List<MatchmakingIdentifier> idsOf(List<MatchmakingJpaEntity> rows) {
        List<MatchmakingIdentifier> ids = new ArrayList<>();
        for (MatchmakingJpaEntity row : rows) {
            ids.add(new MatchmakingIdentifier(row.getMatchmakingId()));
        }
        return ids;
    }
}
