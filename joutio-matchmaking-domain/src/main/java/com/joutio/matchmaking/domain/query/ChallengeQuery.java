package com.joutio.matchmaking.domain.query;

import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.microservice.core.infrastructure.in.api.request.SearchRequest;

/** Requêtes des défis. */
public sealed interface ChallengeQuery {

    /**
     * Une page de défis ({@code SearchResponse<Challenge>}), par la recherche du SDK. Filtres : {@code challengerId},
     * {@code opponentId}, {@code status} (nom de {@code ChallengeStatus}), {@code sourceGameId} ({@code NOT_BLANK} :
     * revanches), {@code createdAt}. Tri par défaut : {@code createdAt}, plus récents d'abord.
     */
    record SearchChallengesQuery(SearchRequest request) implements ChallengeQuery {
    }

    /**
     * Veille des défis du joueur : aucune valeur initiale ({@code null}), puis chaque défi du joueur qui change, envoyé
     * ou reçu, tout statut ({@link Challenge}).
     */
    record WatchChallengesQuery(PlayerIdentifier playerId) implements ChallengeQuery {
    }
}
