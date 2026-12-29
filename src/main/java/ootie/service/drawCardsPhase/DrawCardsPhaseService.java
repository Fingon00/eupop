package ootie.service.drawCardsPhase;

import java.util.List;
import ootie.game.Game;

public class DrawCardsPhaseService {
    public static void drawCardsPhase(Game game) {
        revealEvents(game);
    }

    public static void pickReplaceMissions(Game game) {}

    public static void revealEvents(Game game) {
        int eventsToSetAside = game.getGamePlayers().size() + 1;
        List<String> slice = game.getEventDeckForCurrentAge()
                .subList(
                        0,
                        Math.min(
                                eventsToSetAside,
                                game.getEventDeckForCurrentAge().size()));
        game.getUnrevealedEventCards().addAll(slice);
        slice.clear();

        int eventsToReveal = 3;
        List<String> slice2 = game.getUnrevealedEventCards()
                .subList(
                        0,
                        Math.min(eventsToReveal, game.getUnrevealedEventCards().size()));
        game.getRevealedEventCards().addAll(slice2);
        slice2.clear();
    }
}
