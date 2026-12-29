package ootie.service.drawCardsPhase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.model.ActionCardModel;
import ootie.model.MissionModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DrawCardsPhaseServiceTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void keepingDrawnCardCostsTwoDucatsAndRemovesItFromPendingChoices() {
        Player player = new Player(new Game());
        String actionCardId = getActionCard("administrative").getId();
        player.setDucats(5);
        player.getActionCards().add(actionCardId);
        player.getActionCardsDrawnThisPhase().add(actionCardId);

        DrawCardsPhaseService.keepActionCard(player, actionCardId);

        assertEquals(3, player.getDucats());
        assertTrue(player.getActionCards().contains(actionCardId));
        assertFalse(player.getActionCardsDrawnThisPhase().contains(actionCardId));
    }

    @Test
    void cannotKeepDrawnCardWithoutEnoughDucats() {
        Player player = new Player(new Game());
        String actionCardId = getActionCard("administrative").getId();
        player.setDucats(1);
        player.getActionCards().add(actionCardId);
        player.getActionCardsDrawnThisPhase().add(actionCardId);

        assertThrows(IllegalArgumentException.class, () -> DrawCardsPhaseService.keepActionCard(player, actionCardId));

        assertEquals(1, player.getDucats());
        assertTrue(player.getActionCards().contains(actionCardId));
        assertTrue(player.getActionCardsDrawnThisPhase().contains(actionCardId));
    }

    @Test
    void unpaidDrawnCardMovesToItsMatchingDiscardPile() {
        Game game = new Game();
        Player player = new Player(game);
        ActionCardModel card = getActionCard("diplomatic");
        player.getActionCards().add(card.getId());
        player.getActionCardsDrawnThisPhase().add(card.getId());

        DrawCardsPhaseService.discardUnpaidActionCard(game, player, card.getId());

        assertFalse(player.getActionCards().contains(card.getId()));
        assertFalse(player.getActionCardsDrawnThisPhase().contains(card.getId()));
        assertTrue(game.getDiplomaticActionCardDeckDiscard().contains(card.getId()));
    }

    @Test
    void missionChoicesUseOnlyUnusedMissionsAndRequireAnyPrerequisiteToBeCompleted() {
        Player player = new Player(new Game());
        MissionModel missionWithPrerequisite = Mapper.getMissions().values().stream()
                .filter(mission -> !mission.getPrerequisiteMissions().isEmpty())
                .findFirst()
                .orElseThrow();
        String prerequisiteCode =
                missionWithPrerequisite.getPrerequisiteMissions().getFirst();
        MissionModel prerequisite = Mapper.getMissions().values().stream()
                .filter(mission -> prerequisiteCode.equals(mission.getCode()))
                .findFirst()
                .orElseThrow();
        MissionModel missionWithoutPrerequisites = Mapper.getMissions().values().stream()
                .filter(mission -> mission.getPrerequisiteMissions().isEmpty())
                .findFirst()
                .orElseThrow();

        player.getUnusedMissions()
                .addAll(List.of(missionWithPrerequisite.getId(), missionWithoutPrerequisites.getId()));

        assertEquals(List.of(missionWithoutPrerequisites), DrawCardsPhaseService.getAvailableMissions(player));

        player.getCompletedMissions().add(prerequisite.getId());

        assertTrue(DrawCardsPhaseService.getAvailableMissions(player).stream()
                .anyMatch(mission -> mission.getId().equals(missionWithPrerequisite.getId())));
        assertEquals(2, player.getUnusedMissions().size());
    }

    @Test
    void addingAndReplacingMissionsMovesOnlyThoseIdsBetweenHandAndUnusedDeck() {
        Player player = new Player(new Game());
        List<MissionModel> missionsWithoutPrerequisites = Mapper.getMissions().values().stream()
                .filter(mission -> mission.getPrerequisiteMissions().isEmpty())
                .limit(2)
                .toList();
        String firstMissionId = missionsWithoutPrerequisites.getFirst().getId();
        String replacementMissionId = missionsWithoutPrerequisites.getLast().getId();
        player.getUnusedMissions().addAll(List.of(firstMissionId, replacementMissionId));

        DrawCardsPhaseService.takeMission(player, firstMissionId);

        assertEquals(List.of(firstMissionId), player.getMissions());
        assertEquals(List.of(replacementMissionId), player.getUnusedMissions());

        DrawCardsPhaseService.replaceMission(player, firstMissionId, replacementMissionId);

        assertEquals(List.of(replacementMissionId), player.getMissions());
        assertEquals(List.of(firstMissionId), player.getUnusedMissions());
    }

    private static ActionCardModel getActionCard(String type) {
        return Mapper.getActionCards().values().stream()
                .filter(card -> type.equalsIgnoreCase(card.getType()))
                .findFirst()
                .orElseThrow();
    }
}
