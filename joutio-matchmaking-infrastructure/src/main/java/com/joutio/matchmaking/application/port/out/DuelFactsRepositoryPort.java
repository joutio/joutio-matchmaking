package com.joutio.matchmaking.application.port.out;

import com.joutio.matchmaking.domain.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.QuestionIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.DuelPlan;
import com.joutio.matchmaking.domain.model.OpenRoom;
import com.joutio.matchmaking.domain.model.PendingChallenge;
import com.joutio.matchmaking.domain.model.PlayerName;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.matchmaking.domain.model.TopicXp;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Set;

/** L'écriture des tables {@code cmd_*} de matchmaking, seulement par {@code DuelFactsProjector}. */
@SecondaryPort
public interface DuelFactsRepositoryPort {

    void savePlan(PlayerIdentifier playerId, DuelPlan plan);

    /** Sans échéance : suspendu jusqu'à la réintégration. */
    void suspend(PlayerIdentifier playerId, @Nullable Instant suspendedUntil);

    void reinstate(PlayerIdentifier playerId);

    void saveProfile(PlayerIdentifier playerId, PlayerName pseudonym);

    void saveLanguage(PlayerIdentifier playerId, Language language);

    void saveBlock(PlayerIdentifier blockerId, PlayerIdentifier blockedId);

    void deleteBlock(PlayerIdentifier blockerId, PlayerIdentifier blockedId);

    /** Garde l'Elo du duel le plus récent : un rejeu redonne le même état. */
    void saveRating(PlayerIdentifier playerId, Rating rating, Instant recordedAt);

    void saveTopicXp(PlayerIdentifier playerId, TopicIdentifier topicId, GameIdentifier gameId, TopicXp xp);

    void saveTopic(TopicIdentifier topicId, boolean published);

    void deleteTopic(TopicIdentifier topicId);

    /** Une question créée n'est pas encore approuvée. */
    void saveQuestion(QuestionIdentifier questionId, TopicIdentifier topicId, Set<Language> languages);

    void addQuestionLanguage(QuestionIdentifier questionId, Language language);

    void saveQuestionApproval(QuestionIdentifier questionId, boolean approved);

    void deleteQuestion(QuestionIdentifier questionId);

    void saveGameSeats(GameIdentifier gameId, PlayerIdentifier player1Id, PlayerIdentifier player2Id, boolean player2Bot);

    void saveOpenChallenge(PendingChallenge challenge);

    void deleteOpenChallenge(ChallengeIdentifier challengeId);

    void saveOpenRoom(PlayerIdentifier initiatorId, OpenRoom room);

    void deleteOpenRoom(RoomIdentifier roomId);

    /** Efface les faits du joueur, les blocages et les parties où il figure, et garde la trace de sa suppression. */
    void forget(PlayerIdentifier playerId);
}
