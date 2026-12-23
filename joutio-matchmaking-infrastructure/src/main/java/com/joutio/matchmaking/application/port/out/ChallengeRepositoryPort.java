package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.query.Challenge;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Les défis servis, tenus par {@code ChallengeProjection}. */
@SecondaryPort
public interface ChallengeRepositoryPort {

    void save(Challenge challenge);

    Optional<Challenge> findById(ChallengeIdentifier challengeId);

    /** Une page de défis, par la recherche du SDK ; les plus récents d'abord sans tri demandé. */
    SearchResponse<Challenge> search(SearchRequest request);

    /** Les défis en attente du joueur, envoyés et reçus, les plus récents d'abord. */
    List<Challenge> findPendingByPlayer(PlayerIdentifier playerId);

    /** Les défis en attente entre les deux joueurs, dans un sens ou dans l'autre. */
    List<Challenge> findPendingBetween(PlayerIdentifier playerId, PlayerIdentifier otherPlayerId);

    /** Les défis en attente dont l'échéance précède {@code before} (deadline perdue). */
    List<ChallengeIdentifier> findPendingExpiredBefore(Instant before);

    /** Les défis acceptés dont le salon n'est ni ouvert ni en échec depuis {@code before} (saga perdue). */
    List<ChallengeIdentifier> findAcceptedUpdatedBefore(Instant before);

    /** Les défis terminés sans changement depuis {@code before} (purge perdue). */
    List<ChallengeIdentifier> findSettledUpdatedBefore(Instant before);

    void deleteById(ChallengeIdentifier challengeId);
}
