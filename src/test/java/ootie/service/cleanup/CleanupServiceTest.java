package ootie.service.cleanup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.model.MilestoneModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CleanupServiceTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void endgameRequiresAtLeastOneHundredPrestigeAndTwentyPointLeadOverEveryOpponent() {
        Game game = new Game();
        Player leader = new Player(game);
        leader.setPrestige(100);
        Player opponent = new Player(game);
        opponent.setPrestige(80);
        Player otherOpponent = new Player(game);
        otherOpponent.setPrestige(60);
        game.getPlayers().put("leader", leader);
        game.getPlayers().put("opponent", opponent);
        game.getPlayers().put("other-opponent", otherOpponent);

        assertTrue(CleanupService.hasAnyPlayerTriggeredEndgame(game));

        otherOpponent.setPrestige(81);
        assertFalse(CleanupService.hasAnyPlayerTriggeredEndgame(game));

        leader.setPrestige(99);
        opponent.setPrestige(70);
        otherOpponent.setPrestige(60);
        assertFalse(CleanupService.hasAnyPlayerTriggeredEndgame(game));
    }

    @Test
    void endgameTriggersWhenAllProvinceAndVassalPiecesAreOut() {
        Game game = new Game();
        Player player = new Player(game);
        game.getPlayers().put("player", player);

        addPieces(player.getSmallProvinces(), "small", 20);
        addPieces(player.getLargeProvinces(), "large", 8);
        addPieces(player.getVassalProvinces(), "vassal", 19);

        assertTrue(CleanupService.hasAnyPlayerTriggeredEndgame(game));

        player.getVassalProvinces().removeLast();
        assertFalse(CleanupService.hasAnyPlayerTriggeredEndgame(game));
    }

    @Test
    void randomMilestoneMatchesAgeAndTypeAndExcludesTheReplacedMilestone() {
        String selected = CleanupService.getRandomMilestone(1, "economics", "Full Cabinet");
        MilestoneModel milestone = Mapper.getMilestones().get(selected);

        assertTrue(milestone != null);
        assertEquals(1, milestone.getAge());
        assertEquals("economics", milestone.getType());
        assertFalse("Full Cabinet".equals(selected));
    }

    private static void addPieces(java.util.List<String> pieces, String prefix, int count) {
        for (int i = 0; i < count; i++) {
            pieces.add(prefix + i);
        }
    }
}
