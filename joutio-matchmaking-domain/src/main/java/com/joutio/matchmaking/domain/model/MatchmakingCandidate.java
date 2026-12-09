package com.joutio.matchmaking.domain.model;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.types.ValueObject;

import java.time.Instant;
import java.util.Set;

/** Une recherche en cours, candidate à l'appariement, lue dans le pool. */
public record MatchmakingCandidate(
        MatchmakingIdentifier matchmakingId,
        PlayerIdentifier playerId,
        Set<Language> languages,
        Instant startedAt
) implements ValueObject {

    public MatchmakingCandidate {
        languages = Set.copyOf(languages);
    }
}
