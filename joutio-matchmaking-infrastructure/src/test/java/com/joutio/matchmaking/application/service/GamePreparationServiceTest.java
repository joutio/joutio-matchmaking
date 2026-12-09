package com.joutio.matchmaking.application.service;

import com.joutio.game.domain.command.GameCommand;
import com.joutio.game.domain.model.PlayerType;
import com.joutio.matchmaking.MatchmakingFixtures;
import com.joutio.matchmaking.domain.identifier.GameIdentifier;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.TopicIdentifier;
import com.joutio.matchmaking.domain.model.BotDifficulty;
import com.joutio.matchmaking.domain.model.PlayerSnapshot;
import com.joutio.matchmaking.domain.model.RoomRules;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GamePreparationServiceTest {

    private static final GameIdentifier GAME = new GameIdentifier("game-1");
    private static final TopicIdentifier TOPIC = new TopicIdentifier("topic-1");
    private static final PlayerIdentifier ALICE = new PlayerIdentifier("alice");
    private static final PlayerIdentifier BOB = new PlayerIdentifier("bob");
    private static final PlayerIdentifier BOT = new PlayerIdentifier("joutio-bot");
    private static final PlayerSnapshot ALICE_PROFILE = MatchmakingFixtures.player("Alice", Language.FR, 0);
    private static final PlayerSnapshot BOB_PROFILE = MatchmakingFixtures.player("Bob", Language.EN, 0);

    private final GamePreparationService preparation = new GamePreparationService();

    @Test
    void aBotRoom_createsAGameAgainstTheBot() {
        GameCommand.CreateGameCommand command = preparation.createGameCommand(
                GAME,
                TOPIC,
                new GamePreparationService.RoomPlayers(ALICE, ALICE_PROFILE, BOT, null, BotDifficulty.HARD),
                MatchmakingFixtures.questionsForAGame());

        assertThat(command.player2Type()).isEqualTo(PlayerType.BOT);
        assertThat(command.player2Id().value()).isEqualTo(BOT.value());
        assertThat(command.botDifficulty()).isEqualTo(com.joutio.game.domain.model.BotDifficulty.HARD);
        assertThat(command.player2Progress().rating()).isNull();
        assertThat(command.questions().values()).hasSize(RoomRules.QUESTIONS_PER_GAME);
    }

    @Test
    void aHumanRoom_carriesBothPlayersAndTheirRating() {
        GameCommand.CreateGameCommand command = preparation.createGameCommand(
                GAME,
                TOPIC,
                new GamePreparationService.RoomPlayers(ALICE, ALICE_PROFILE, BOB, BOB_PROFILE, null),
                MatchmakingFixtures.questionsForAGame());

        assertThat(command.player2Type()).isEqualTo(PlayerType.HUMAN);
        assertThat(command.player2Name().value()).isEqualTo("Bob");
        assertThat(command.botDifficulty()).isNull();
        assertThat(command.player1Progress().rating()).isEqualTo(1_000);
    }
}
