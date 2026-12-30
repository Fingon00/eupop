package ootie.service.peaceNrebels;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GainRemoveUnrestServiceTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void botAddsWarUnrestToLargeProvincesFirstAndIgnoresStability() {
        Game game = new Game();
        Player bot = addBot(game, "TestBot");
        bot.setStability(-3);
        bot.setAtWarWith(List.of("Enemy"));
        bot.getLargeProvinces().addAll(List.of("Zulu", "Alpha"));
        bot.getSmallProvinces().add("Beta");

        GainRemoveUnrestService.gainRemoveUnrest(game);

        assertEquals(List.of("Alpha", "Zulu"), bot.getUnrestProvinces());
    }

    @Test
    void botWithOneOrTwoAdministrativeIdeasRemovesOneUnrestFromLargeProvinceFirst() {
        Game game = new Game();
        Player bot = addBot(game, "TestBot");
        bot.getIdeas().addAll(administrativeIdeaIDs(2));
        bot.getLargeProvinces().addAll(List.of("Large B", "Large A"));
        bot.getSmallProvinces().add("Small");
        bot.getUnrestProvinces().addAll(List.of("Small", "Large B", "Large A"));

        GainRemoveUnrestService.gainRemoveUnrest(game);

        assertEquals(List.of("Small", "Large B"), bot.getUnrestProvinces());
    }

    @Test
    void botWithAtLeastThreeAdministrativeIdeasRemovesTwoUnrest() {
        Game game = new Game();
        Player bot = addBot(game, "TestBot");
        bot.getIdeas().addAll(administrativeIdeaIDs(3));
        bot.getLargeProvinces().addAll(List.of("Large B", "Large A"));
        bot.getSmallProvinces().add("Small");
        bot.getUnrestProvinces().addAll(List.of("Small", "Large B", "Large A"));

        GainRemoveUnrestService.gainRemoveUnrest(game);

        assertEquals(List.of("Small"), bot.getUnrestProvinces());
    }

    @Test
    void humanWarAndStabilityEffectsAreAdditive() {
        Game game = new Game();
        Player player = new Player(game);
        player.setRealm("TestPlayer");
        player.setStability(-2);
        player.setAtWarWith(List.of("Enemy"));
        player.getLargeProvinces().addAll(List.of("Large A", "Large B", "Large C"));
        game.getPlayers().put(player.getRealm(), player);

        GainRemoveUnrestService.gainRemoveUnrest(game);

        assertEquals(3, player.getGainRemoveUnrestAddRemainingThisPhase());
        assertEquals(0, player.getGainRemoveUnrestRemoveRemainingThisPhase());
    }

    @Test
    void humanAtWarWithHighStabilityMustAddAndMayRemoveUnrest() {
        Game game = new Game();
        Player player = new Player(game);
        player.setRealm("TestPlayer");
        player.setStability(2);
        player.setAtWarWith(List.of("Enemy"));
        player.getLargeProvinces().add("Large");
        player.getSmallProvinces().add("Small");
        player.getUnrestProvinces().add("Small");
        game.getPlayers().put(player.getRealm(), player);

        GainRemoveUnrestService.gainRemoveUnrest(game);

        assertEquals(2, player.getGainRemoveUnrestAddRemainingThisPhase());
        assertEquals(1, player.getGainRemoveUnrestRemoveRemainingThisPhase());
    }

    private static Player addBot(Game game, String realm) {
        Player bot = new Player(game);
        bot.setRealm(realm);
        bot.setBot(true);
        game.getPlayers().put(realm, bot);
        return bot;
    }

    private static List<String> administrativeIdeaIDs(int count) {
        return Mapper.getIdeas().values().stream()
                .filter(idea -> "administrative".equalsIgnoreCase(idea.getType()))
                .map(idea -> idea.getId())
                .limit(count)
                .toList();
    }
}
