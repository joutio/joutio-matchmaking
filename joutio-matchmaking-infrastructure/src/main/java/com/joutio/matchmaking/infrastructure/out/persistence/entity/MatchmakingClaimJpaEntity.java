package com.joutio.matchmaking.infrastructure.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

import java.time.Instant;

/**
 * Réservation d'une recherche par un appariement. La clé primaire la rend exclusive entre répliques ; la ligne ne
 * dépend pas de {@code matchmaking_entry}, que la projection peut ne pas avoir encore écrite. Toujours insérée, jamais
 * fusionnée : une réservation déjà prise viole la clé.
 */
@Getter
@Setter
@Entity
@Table(name = "matchmaking_claim")
public class MatchmakingClaimJpaEntity implements Persistable<String> {

    @Id
    @Column(name = "matchmaking_id")
    private String matchmakingId;

    @Column(name = "claimed_at", nullable = false)
    private Instant claimedAt;

    @Override
    public String getId() {
        return matchmakingId;
    }

    @Override
    public boolean isNew() {
        return true;
    }
}
