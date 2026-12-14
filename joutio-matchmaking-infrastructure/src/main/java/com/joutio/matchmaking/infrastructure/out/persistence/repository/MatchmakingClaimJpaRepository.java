package com.joutio.matchmaking.infrastructure.out.persistence.repository;

import com.joutio.matchmaking.infrastructure.out.persistence.entity.MatchmakingClaimJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.sql.Timestamp;

public interface MatchmakingClaimJpaRepository extends JpaRepository<MatchmakingClaimJpaEntity, String> {

    /** Réserve la recherche si elle est libre ; renvoie 0 si elle était déjà réservée (pas d'exception, pas de log). */
    @Modifying
    @Query(value = """
            insert into matchmaking_claim (matchmaking_id, claimed_at)
            values (:matchmakingId, :claimedAt)
            on conflict (matchmaking_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(@Param("matchmakingId") String matchmakingId, @Param("claimedAt") Timestamp claimedAt);
}
