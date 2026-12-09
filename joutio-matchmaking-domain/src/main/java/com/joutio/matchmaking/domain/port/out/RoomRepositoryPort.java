package com.joutio.matchmaking.domain.port.out;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.query.Room;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Les salles servies, tenues par {@code RoomProjection}. */
@SecondaryPort
public interface RoomRepositoryPort {

    void save(Room room);

    Optional<Room> findById(RoomIdentifier roomId);

    /** Les salles non terminées d'un joueur, les plus récentes d'abord. */
    List<Room> findActiveByPlayer(PlayerIdentifier playerId);

    /** Les salles {@code INVITED} ou {@code WAITING_PLAYERS} qui réunissent les deux joueurs. */
    List<Room> findOpenBetween(PlayerIdentifier playerId, PlayerIdentifier otherPlayerId);

    /** Les salles {@code WAITING_PLAYERS} où le joueur est présent. */
    List<Room> findWaitingWherePresent(PlayerIdentifier playerId);

    /** Les salles {@code INVITED} ou {@code WAITING_PLAYERS} dont l'échéance précède {@code before}. */
    List<RoomIdentifier> findOpenExpiredBefore(Instant before);

    /** Les salles en préparation sans changement depuis {@code before}. */
    List<RoomIdentifier> findPreparingUpdatedBefore(Instant before);

    /** Les salles terminées sans changement depuis {@code before} (purge perdue). */
    List<RoomIdentifier> findTerminalUpdatedBefore(Instant before);

    void deleteById(RoomIdentifier roomId);
}
