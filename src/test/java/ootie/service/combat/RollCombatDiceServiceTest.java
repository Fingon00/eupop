package ootie.service.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.service.emoji.ApplicationEmojiService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RollCombatDiceServiceTest {

    private static String landArea;
    private static final String SEA_AREA = "combat_test_sea";

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
        ApplicationEmojiService.spoofEmojis();
        landArea = Mapper.getAreas().keySet().stream().findFirst().orElseThrow();
    }

    @Test
    void autoAssignmentPrioritizesAllegianceBeforeUnitType() {
        Game game = new Game();
        Player target = new Player(game);
        target.getArmy1().setLocation(landArea);
        target.getArmy1().setAlliedCavalry(1);
        target.getArmy1().setMercenaryInfantry(1);
        target.getArmy1().setInfantry(1);

        RollCombatDiceService.AutoAssignment preview =
                RollCombatDiceService.planAutoAssignment(game, target, landArea, 2);

        assertEquals(2, preview.assignedHits());
        assertEquals(0, preview.remainingHits());
        assertTrue(preview.summary().contains("Allied cavalry"));
        assertTrue(preview.summary().contains("Mercenary infantry"));
        assertEquals(1, target.getArmy1().getAlliedCavalry());
        assertEquals(1, target.getArmy1().getMercenaryInfantry());

        RollCombatDiceService.AutoAssignment assignment =
                RollCombatDiceService.autoAssignHits(game, target, landArea, 2);

        assertEquals(2, assignment.assignedHits());
        assertEquals(0, assignment.remainingHits());
        assertEquals(0, target.getArmy1().getAlliedCavalry());
        assertEquals(0, target.getArmy1().getMercenaryInfantry());
        assertEquals(1, target.getArmy1().getInfantry());
    }

    @Test
    void navalAssignmentDamagesHeavyShipBeforeOtherUnits() {
        Game game = new Game();
        Player target = new Player(game);
        target.getFleet().setLocation(SEA_AREA);
        target.getFleet().setHeavyShips(1);
        target.getFleet().setGalleys(1);
        target.getFleet().setLightShips(1);
        target.getLightShips().put(SEA_AREA, new int[] {1, 1});

        RollCombatDiceService.autoAssignHits(game, target, SEA_AREA, 1);

        assertEquals(1, target.getFleet().getHeavyShips());
        assertEquals(1, target.getFleet().getDamagedHeavyShips());
        assertEquals(1, target.getFleet().getGalleys());
        assertEquals(1, target.getFleet().getLightShips());
        assertEquals(1, target.getLightShips().get(SEA_AREA)[0]);

        RollCombatDiceService.autoAssignHits(game, target, SEA_AREA, 1);
        assertEquals(0, target.getFleet().getGalleys());
        assertEquals(1, target.getFleet().getLightShips());
        assertEquals(1, target.getLightShips().get(SEA_AREA)[0]);

        RollCombatDiceService.autoAssignHits(game, target, SEA_AREA, 1);
        assertEquals(0, target.getFleet().getLightShips());
        assertEquals(1, target.getLightShips().get(SEA_AREA)[0]);

        RollCombatDiceService.autoAssignHits(game, target, SEA_AREA, 1);
        assertEquals(0, target.getLightShips().get(SEA_AREA)[0]);

        RollCombatDiceService.autoAssignHits(game, target, SEA_AREA, 1);
        assertEquals(0, target.getFleet().getHeavyShips());
        assertEquals(0, target.getFleet().getDamagedHeavyShips());
    }

    @Test
    void mainDefenderIsFirstOpponentAtWarWithUnitsInArea() {
        Game game = new Game();
        Player active = new Player(game);
        active.setRealm("active");
        active.setAtWarWith(java.util.List.of("defender"));
        Player defender = new Player(game);
        defender.setRealm("defender");
        defender.getArmy1().setLocation(landArea);
        defender.getArmy1().setInfantry(1);
        Map<String, Player> players = new LinkedHashMap<>();
        players.put("active-user", active);
        players.put("defender-user", defender);
        game.setPlayers(players);
        game.setActivePlayerID("active-user");

        assertEquals("defender", game.getMainDefender(landArea));
        defender.getArmy1().setInfantry(0);
        assertNull(game.getMainDefender(landArea));
    }
}
