package ootie.service.cleanup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import org.junit.jupiter.api.Test;

class EndofAgeRoutineServiceTest {

    @Test
    void playerOrderStartsWithTheCurrentFirstPlayer() {
        Game game = new Game();
        game.setPlayerOrder(List.of("France", "Castile", "England"));
        Player france = addPlayer(game, "France", "1");
        Player castile = addPlayer(game, "Castile", "2");
        Player england = addPlayer(game, "England", "3");
        castile.setFirstPlayer(true);

        assertEquals(
                List.of("Castile", "England", "France"),
                EndofAgeRoutineService.getPlayersInTurnOrder(game).stream()
                        .map(Player::getRealm)
                        .toList());
        assertSame(france, game.getPlayerByRealmOrColor("France"));
        assertSame(england, game.getPlayerByRealmOrColor("England"));
    }

    @Test
    void royalMarriageOptionsPreferNpcRealmsWhenAvailable() {
        Game game = new Game();
        Player france = addPlayer(game, "France", "1");
        addPlayer(game, "Castile", "2");
        france.getRoyalMarriages().addAll(List.of("Castile", "Ottomans"));

        assertEquals(List.of("Ottomans"), EndofAgeRoutineService.getRoyalMarriageRemovalOptions(game, france));

        france.getRoyalMarriages().remove("Ottomans");
        assertEquals(List.of("Castile"), EndofAgeRoutineService.getRoyalMarriageRemovalOptions(game, france));
    }

    @Test
    void nextMarriageResolutionSkipsBotsAndPlayersWithNoRemainingMarriages() {
        Game game = new Game();
        Player france = addPlayer(game, "France", "1");
        Player castile = addPlayer(game, "Castile", "2");
        Player england = addPlayer(game, "England", "3");
        castile.setBot(true);
        castile.getRoyalMarriages().add("France");
        england.getRoyalMarriages().add("France");

        assertSame(
                england, EndofAgeRoutineService.getNextRoyalMarriageReturnPlayer(List.of(france, castile, england), 0));

        england.getRoyalMarriages().clear();
        assertNull(EndofAgeRoutineService.getNextRoyalMarriageReturnPlayer(List.of(france, castile, england), 0));
    }

    @Test
    void removingPlayerMarriageAlsoRemovesTheReciprocalMarriage() {
        Game game = new Game();
        Player france = addPlayer(game, "France", "1");
        Player castile = addPlayer(game, "Castile", "2");
        france.getRoyalMarriages().addAll(List.of("Castile", "Ottomans"));
        castile.getRoyalMarriages().add("France");

        Player counterpart = EndofAgeRoutineService.removeRoyalMarriageAndReciprocate(game, france, "Castile");

        assertSame(castile, counterpart);
        assertEquals(List.of("Ottomans"), france.getRoyalMarriages());
        assertTrue(castile.getRoyalMarriages().isEmpty());
    }

    private static Player addPlayer(Game game, String realm, String userId) {
        Player player = new Player(game);
        player.setRealm(realm);
        player.setUserID(userId);
        game.getPlayers().put(userId, player);
        return player;
    }
}
