package ootie.service.cleanup;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.model.ActionCardModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CleanupServiceDiscardTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void discardedActionCardMovesFromHandToItsTypeDiscardPile() {
        Game game = new Game();
        Player player = new Player(game);
        player.setRealm("France");
        ActionCardModel card = Mapper.getActionCards().values().stream()
                .filter(actionCard -> "administrative".equals(actionCard.getType()))
                .findFirst()
                .orElseThrow();
        player.getActionCards().add(card.getId());

        CleanupService.discardActionCard(game, player, card.getId());

        assertFalse(player.getActionCards().contains(card.getId()));
        assertTrue(game.getAdministrativeActionCardDeckDiscard().contains(card.getId()));
    }
}
