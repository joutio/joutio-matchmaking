package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.query.Matchmaking;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Les recherches servies, tenues par {@code MatchmakingProjection}. */
@SecondaryPort
public interface MatchmakingRepositoryPort {

    void save(Matchmaking matchmaking);

    Optional<Matchmaking> findById(MatchmakingIdentifier matchmakingId);

    /** Les recherches en cours d'un joueur. */
    List<Matchmaking> findSearchingByPlayer(PlayerIdentifier playerId);

    /** Les recherches encore {@code SEARCHING} dont l'échéance précède {@code before} (deadline perdue). */
    List<MatchmakingIdentifier> findSearchingExpiredBefore(Instant before);

    /** Les recherches terminées sans changement depuis {@code before} (purge perdue). */
    List<MatchmakingIdentifier> findTerminalUpdatedBefore(Instant before);

    void deleteById(MatchmakingIdentifier matchmakingId);
}
