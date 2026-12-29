package ootie.service.cleanup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.model.IdeaModel;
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
    void leastPrestigeChoiceRequiresAUniqueLowestPlayer() {
        Game game = new Game();
        Player leastPrestige = new Player(game);
        leastPrestige.setPrestige(5);
        Player other = new Player(game);
        other.setPrestige(10);
        game.getPlayers().put("least", leastPrestige);
        game.getPlayers().put("other", other);

        assertSame(leastPrestige, EndofAgeRoutineService.getUniqueLeastPrestigePlayer(game));

        other.setPrestige(5);
        assertNull(EndofAgeRoutineService.getUniqueLeastPrestigePlayer(game));
    }

    @Test
    void randomMilestoneMatchesAgeAndTypeAndExcludesTheReplacedMilestone() {
        String selected = EndofAgeRoutineService.getRandomMilestone(1, "economics", "Full Cabinet", false);
        MilestoneModel milestone = Mapper.getMilestones().get(selected);

        assertTrue(milestone != null);
        assertEquals(1, milestone.getAge());
        assertEquals("economics", milestone.getType());
        assertFalse("Full Cabinet".equals(selected));
    }

    @Test
    void replacesOnlyUnresearchedNonBasicIdeasWithAgeAndTypeCompatibleIdeas() {
        Game game = new Game();
        game.setAge(1);
        game.setAdministrativeIdeas(List.of("ADM-Tolerance", "ADM-Bureaucracy", "ADM-Church-Attendance-Duty"));
        game.setDiplomaticIdeas(List.of("DIP-Quest-for-the-New-World", "DIP-Cabinet", "DIP-Efficient-Spies"));
        game.setMilitaryIdeas(List.of("MIL-Cannons", "MIL-Military-Drill", "MIL-Serfdom"));

        Player researcher = new Player(game);
        researcher.getIdeas().add("ADM-Bureaucracy");
        game.getPlayers().put("researcher", researcher);

        EndofAgeRoutineService.replaceUnresearchedIdeas(game);

        assertEquals("ADM-Tolerance", game.getAdministrativeIdeas().get(0));
        assertEquals("ADM-Bureaucracy", game.getAdministrativeIdeas().get(1));
        assertReplacement(
                game,
                game.getAdministrativeIdeas().get(2),
                "administrative",
                List.of("ADM-Tolerance", "ADM-Bureaucracy", "ADM-Church-Attendance-Duty"));
        assertEquals("DIP-Quest-for-the-New-World", game.getDiplomaticIdeas().get(0));
        assertReplacement(
                game,
                game.getDiplomaticIdeas().get(1),
                "diplomatic",
                List.of("DIP-Quest-for-the-New-World", "DIP-Cabinet", "DIP-Efficient-Spies"));
        assertReplacement(
                game,
                game.getDiplomaticIdeas().get(2),
                "diplomatic",
                List.of("DIP-Quest-for-the-New-World", "DIP-Cabinet", "DIP-Efficient-Spies"));
        assertEquals("MIL-Cannons", game.getMilitaryIdeas().get(0));
        assertReplacement(
                game,
                game.getMilitaryIdeas().get(1),
                "military",
                List.of("MIL-Cannons", "MIL-Military-Drill", "MIL-Serfdom"));
        assertReplacement(
                game,
                game.getMilitaryIdeas().get(2),
                "military",
                List.of("MIL-Cannons", "MIL-Military-Drill", "MIL-Serfdom"));
    }

    @Test
    void replacesSpecificIdeaWithoutChangingOtherDisplayedIdeas() {
        Game game = new Game();
        game.setAge(2);
        List<String> currentIdeas = List.of("ADM-Tolerance", "ADM-Bureaucracy", "ADM-Church-Attendance-Duty");
        game.setAdministrativeIdeas(currentIdeas);
        String selectedReplacement = Mapper.getIdeas().values().stream()
                .filter(idea -> "administrative".equalsIgnoreCase(idea.getType()))
                .filter(idea -> idea.getAge() <= game.getAge())
                .map(IdeaModel::getId)
                .filter(id -> !currentIdeas.contains(id))
                .findFirst()
                .orElseThrow();

        EndofAgeRoutineService.replaceIdea(game, "ADM-Church-Attendance-Duty", selectedReplacement);

        assertEquals("ADM-Tolerance", game.getAdministrativeIdeas().get(0));
        assertEquals("ADM-Bureaucracy", game.getAdministrativeIdeas().get(1));
        assertEquals(selectedReplacement, game.getAdministrativeIdeas().get(2));
        assertReplacement(game, selectedReplacement, "administrative", currentIdeas);
    }

    @Test
    void replacesSpecificMilestoneWithSelectedSameTypeCurrentAgeMilestone() {
        Game game = new Game();
        game.setAge(1);
        game.setEconomicMilestones(List.of("Full Cabinet"));
        String selectedReplacement = Mapper.getMilestones().values().stream()
                .filter(milestone -> "economics".equalsIgnoreCase(milestone.getType()))
                .filter(milestone -> milestone.getAge() == game.getAge())
                .filter(milestone -> milestone.getSource() == ootie.model.Source.ComponentSource.base)
                .map(MilestoneModel::getId)
                .filter(id -> !"Full Cabinet".equals(id))
                .findFirst()
                .orElseThrow();

        EndofAgeRoutineService.replaceMilestone(game, "Full Cabinet", selectedReplacement);

        assertEquals(List.of(selectedReplacement), game.getEconomicMilestones());
        MilestoneModel replacement = Mapper.getMilestones().get(selectedReplacement);
        assertEquals("economics", replacement.getType());
        assertEquals(game.getAge(), replacement.getAge());
    }

    private static void assertReplacement(Game game, String ideaId, String type, List<String> previousIdeas) {
        IdeaModel idea = Mapper.getIdeas().get(ideaId);
        assertTrue(idea != null);
        assertFalse(previousIdeas.contains(ideaId));
        assertEquals(type, idea.getType());
        assertTrue(idea.getAge() <= game.getAge());
    }

    private static void addPieces(java.util.List<String> pieces, String prefix, int count) {
        for (int i = 0; i < count; i++) {
            pieces.add(prefix + i);
        }
    }
}
