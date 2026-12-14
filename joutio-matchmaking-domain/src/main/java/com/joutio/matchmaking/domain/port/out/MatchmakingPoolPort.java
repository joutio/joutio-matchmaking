package com.joutio.matchmaking.domain.port.out;

import com.joutio.matchmaking.domain.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.MatchmakingCandidate;
import com.joutio.matchmaking.domain.model.Rating;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

/**
 * Le pool des recherches en cours, lu dans les recherches servies. Reconstructible depuis les
 * {@code MatchmakingStartedEvent} : un autre index pourrait le remplacer sans changer le domaine.
 */
@SecondaryPort
public interface MatchmakingPoolPort {

    /**
     * Les recherches en cours du sujet, d'un autre joueur, non réservées, à {@code MatchmakingRules.RATING_WINDOW} d'Elo
     * au plus : Elo le plus proche, puis les plus anciennes d'abord. Les langues se filtrent ensuite.
     */
    List<MatchmakingCandidate> candidates(TopicIdentifier topicId, Rating rating, PlayerIdentifier excludedPlayerId,
                                          int limit);

    /**
     * Réserve la paire en une fois : réussit seulement si aucune des deux recherches n'est déjà réservée. Une recherche
     * appariée ne peut plus être prise par un tiers, même avant sa projection.
     */
    boolean claimPair(MatchmakingIdentifier matchmakingId, MatchmakingIdentifier candidateMatchmakingId);

    /** Vrai si la recherche est déjà réservée, comme initiatrice ou comme candidate d'un appariement en cours. */
    boolean isClaimed(MatchmakingIdentifier matchmakingId);
}
