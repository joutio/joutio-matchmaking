package com.joutio.matchmaking.application.service;

import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.model.GameQuestions;
import com.joutio.game.domain.model.PlayerProgressSnapshot;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.Choice;
import com.joutio.matchmaking.domain.model.DrawnQuestions;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.QuestionContent;
import com.joutio.matchmaking.domain.model.QuestionSnapshot;
import com.joutio.matchmaking.domain.model.Rating;
import com.joutio.microservice.core.domain.constant.JoutioConstants;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Assemble la commande de création de partie (contrat de game) depuis la salle : ses types locaux deviennent ceux de
 * game. Le bot d'un entraînement est le compte système, joué par game.
 */
@Service
@Component
public class GamePreparationService {

    /** Les joueurs de la salle : l'initiateur, puis l'invité ({@code invitee} absent pour le bot). */
    public record RoomPlayers(
            PlayerIdentifier initiatorId,
            PlayerSnapshot initiator,
            PlayerIdentifier inviteeId,
            @Nullable PlayerSnapshot invitee,
            @Nullable BotDifficulty botDifficulty
    ) {
    }

    public GameCommand.CreateGameCommand createGameCommand(GameIdentifier gameId,
                                                           TopicIdentifier topicId,
                                                           RoomPlayers players,
                                                           DrawnQuestions questions) {
        PlayerSnapshot initiator = players.initiator();
        PlayerSnapshot invitee = players.invitee();
        com.joutio.game.domain.model.PlayerName inviteeName =
                new com.joutio.game.domain.model.PlayerName(JoutioConstants.SYSTEM_USER_NAME);
        PlayerType inviteeType = PlayerType.BOT;
        PlayerProgressSnapshot inviteeProgress = new PlayerProgressSnapshot(null);
        com.joutio.game.domain.model.BotDifficulty botDifficulty = null;
        if (invitee == null) {
            botDifficulty = com.joutio.game.domain.model.BotDifficulty.valueOf(players.botDifficulty().name());
        } else {
            inviteeName = new com.joutio.game.domain.model.PlayerName(invitee.name().value());
            inviteeType = PlayerType.HUMAN;
            inviteeProgress = progressOf(invitee);
        }
        return new GameCommand.CreateGameCommand(
                new com.joutio.game.domain.identifier.GameIdentifier(gameId.value()),
                new com.joutio.game.domain.identifier.TopicIdentifier(topicId.value()),
                new com.joutio.game.domain.identifier.PlayerIdentifier(players.initiatorId().value()),
                new com.joutio.game.domain.model.PlayerName(initiator.name().value()),
                new com.joutio.game.domain.identifier.PlayerIdentifier(players.inviteeId().value()),
                inviteeName,
                inviteeType,
                botDifficulty,
                progressOf(initiator),
                inviteeProgress,
                toGameQuestions(questions));
    }

    private static PlayerProgressSnapshot progressOf(PlayerSnapshot player) {
        Rating rating = player.rating();
        if (rating == null) {
            return new PlayerProgressSnapshot(null);
        }
        return new PlayerProgressSnapshot(rating.value());
    }

    private static GameQuestions toGameQuestions(DrawnQuestions questions) {
        List<com.joutio.game.domain.model.QuestionSnapshot> snapshots = new ArrayList<>();
        for (QuestionSnapshot question : questions.values()) {
            snapshots.add(toGameQuestion(question));
        }
        return new GameQuestions(snapshots);
    }

    private static com.joutio.game.domain.model.QuestionSnapshot toGameQuestion(QuestionSnapshot question) {
        Map<Language, com.joutio.game.domain.model.QuestionContent> translations = new EnumMap<>(Language.class);
        question.translations().values().forEach((language, content) ->
                translations.put(language, toGameContent(content)));
        com.joutio.game.domain.model.MediaUrl imageUrl = null;
        if (question.imageUrl() != null) {
            imageUrl = new com.joutio.game.domain.model.MediaUrl(question.imageUrl().value());
        }
        com.joutio.game.domain.model.QuestionDifficulty difficulty = null;
        if (question.difficulty() != null) {
            difficulty = com.joutio.game.domain.model.QuestionDifficulty.valueOf(question.difficulty().name());
        }
        return new com.joutio.game.domain.model.QuestionSnapshot(
                new com.joutio.game.domain.identifier.QuestionIdentifier(question.questionId().value()),
                new com.joutio.game.domain.model.QuestionContents(translations),
                imageUrl,
                difficulty,
                toGameChoice(question.correctAnswer()));
    }

    private static com.joutio.game.domain.model.QuestionContent toGameContent(QuestionContent content) {
        Map<com.joutio.game.domain.model.Choice, String> answers =
                new EnumMap<>(com.joutio.game.domain.model.Choice.class);
        content.answers().values().forEach((choice, text) -> answers.put(toGameChoice(choice), text));
        com.joutio.game.domain.model.ImageAlt imageAlt = null;
        if (content.imageAlt() != null) {
            imageAlt = new com.joutio.game.domain.model.ImageAlt(content.imageAlt().value());
        }
        return new com.joutio.game.domain.model.QuestionContent(
                new com.joutio.game.domain.model.QuestionText(content.text().value()),
                new com.joutio.game.domain.model.QuestionAnswers(answers),
                imageAlt);
    }

    private static com.joutio.game.domain.model.Choice toGameChoice(Choice choice) {
        return com.joutio.game.domain.model.Choice.valueOf(choice.name());
    }
}
