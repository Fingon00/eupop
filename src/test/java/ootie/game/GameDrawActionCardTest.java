package ootie.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ootie.image.Mapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GameDrawActionCardTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void reshufflesOlderDiscardsAndKeepsTopFiveInDiscard() {
        Game game = new Game();
        Player player = new Player(game);
        List<String> discardedCards = getCardIds("administrative", 7);
        List<String> topFiveDiscards = discardedCards.subList(2, 7);
        game.getAdministrativeActionCardDeckDiscard().addAll(discardedCards);

        game.drawActionCard(player, "administrative");

        assertEquals(topFiveDiscards, game.getAdministrativeActionCardDeckDiscard());
        assertEquals(1, player.getActionCards().size());
        assertEquals(1, game.getAdministrativeActionCardDeck().size());
        assertFalse(topFiveDiscards.contains(player.getActionCards().getFirst()));
    }

    @Test
    void reshufflesWholeDiscardWhenItHasFiveOrFewerCards() {
        Game game = new Game();
        Player player = new Player(game);
        List<String> discardedCards = getCardIds("military", 5);
        game.getMilitaryActionCardDeckDiscard().addAll(discardedCards);

        game.drawActionCard(player, "military");

        assertTrue(game.getMilitaryActionCardDeckDiscard().isEmpty());
        assertEquals(1, player.getActionCards().size());
        assertEquals(4, game.getMilitaryActionCardDeck().size());
        assertEquals(
                5,
                player.getActionCards().size()
                        + game.getMilitaryActionCardDeck().size());
        assertTrue(discardedCards.contains(player.getActionCards().getFirst()));
    }

    @Test
    void throwsWhenBothDeckAndDiscardPileAreEmpty() {
        Game game = new Game();
        Player player = new Player(game);

        assertThrows(IllegalStateException.class, () -> game.drawActionCard(player, "diplomatic"));
    }

    private static List<String> getCardIds(String type, int count) {
        List<String> ids = Mapper.getActionCards().values().stream()
                .filter(card -> type.equalsIgnoreCase(card.getType()))
                .map(card -> card.getId())
                .limit(count)
                .toList();
        assertEquals(count, ids.size(), "Expected enough " + type + " Action Cards for this test");
        return ids;
    }
}
