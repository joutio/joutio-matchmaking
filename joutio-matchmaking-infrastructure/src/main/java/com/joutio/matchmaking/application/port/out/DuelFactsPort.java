package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BlockRelations;
import com.joutio.matchmaking.domain.model.DuelAccount;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRooms;
import com.joutio.matchmaking.domain.model.PendingChallenges;
import com.joutio.matchmaking.domain.model.PlayableTopic;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.RematchSource;
import com.joutio.matchmaking.domain.model.TopicLanguageCoverage;
import com.joutio.microservice.core.application.port.AggregatePort;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.Optional;

/**
 * Les faits des duels, lus dans les mini-projections côté commande ({@code cmd_*}, groupe
 * {@code matchmaking-command-duel}) : plan, compte, profil, langue, Elo et XP des joueurs, blocages, sujets et
 * questions, sièges des parties, défis en attente et salons ouverts. Aucune règle ici, le domaine juge. Injecté
 * seulement en paramètre d'un {@code @CommandHandler}.
 */
@SecondaryPort
@AggregatePort
public interface DuelFactsPort {

    /** Sans fait recopié : {@code FREE}. */
    DuelPlan planOf(PlayerIdentifier playerId);

    /** Vide pour un joueur sans profil connu dont le compte n'a pas été supprimé. */
    Optional<DuelAccount> accountOf(PlayerIdentifier playerId);

    /** Les joueurs en relation de blocage avec lui, dans un sens ou dans l'autre. */
    BlockRelations blockRelationsOf(PlayerIdentifier playerId);

    /** Un sujet inconnu n'est pas publié. */
    PlayableTopic topicOf(TopicIdentifier topicId);

    /** Calculée sur les questions approuvées du sujet ; vide de questions pour un sujet inconnu. */
    TopicLanguageCoverage coverageOf(TopicIdentifier topicId);

    Optional<RematchSource> rematchSourceOf(GameIdentifier gameId);

    /** Les défis en attente où il joue, envoyés ou reçus. */
    PendingChallenges pendingChallengesOf(PlayerIdentifier playerId);

    /** Les salons partagés et bot qu'il a ouverts et qui attendent encore leurs joueurs. */
    OpenRooms openRoomsOf(PlayerIdentifier initiatorId);

    /** Vide pour un joueur sans profil : pseudonyme, langue (par défaut celle de player), XP du sujet, Elo. */
    Optional<PlayerSnapshot> snapshotOf(PlayerIdentifier playerId, TopicIdentifier topicId);

    /** Vide tant qu'il n'a pas d'Elo. */
    Optional<Rating> ratingOf(PlayerIdentifier playerId);

    /** Sa langue, par défaut celle de player. */
    Language languageOf(PlayerIdentifier playerId);
}
