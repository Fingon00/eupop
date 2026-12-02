package ootie.service.bot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.message.MessageHelper;

@UtilityClass
public class BotPapalCuriaActionService {
    public static boolean papalCuriaAction(Player bot, Game game) {
        boolean resolved = false;

        if (bot.getStateReligion().contains("Catholic")
                || bot.getStateReligion().contains("Counter")) {
            boolean isUncontestedPapalController = isUncontestedPapalController(bot, game);
            if (isUncontestedPapalController) {
                if (game.getAge() < 3) {
                    boolean isAdjacentTo2MuslimProvWithNoExcomCrusade = false; // TODO: Figure this out
                    if (isAdjacentTo2MuslimProvWithNoExcomCrusade) {
                        // TODO: Place a crusade token on Area and a claim
                        bot.scorePrestige(1, "it declaring a crusade against the Muslims.");
                        // Recruit 2 units if able
                        // Military Action
                        resolved = true;
                    } else {
                        boolean otherCatholicsNNoActiveCrusadeExcom = false; // TODO: Figure this out
                        if (otherCatholicsNNoActiveCrusadeExcom) {
                            // TODO: EXCOM opponent
                            resolved = true;
                        }
                    }
                }
            } else {
                boolean otherCatholicsNNoActiveCrusadeExcom = false;
                if (game.getAge() < 3 && otherCatholicsNNoActiveCrusadeExcom) {
                    // EXCOM opponent
                    resolved = true;
                } else {
                    game.getNonRomaCardinals().add(0, bot.getRealm());
                    if (bot == game.getPapalController() && bot.isExcommunicated()) {
                        bot.setExcommunicated(false);
                        MessageHelper.sendMessageToChannel(
                                game.getMainGameChannel(),
                                bot.getRepresentation() + " has removed excommunication from their realm.");
                    }
                    resolved = true;
                }
            }
        }

        return resolved;
    }

    public static boolean isUncontestedPapalController(Player bot, Game game) {
        boolean isUncontestedPapalController = true;
        List<String> cardinals = new ArrayList<>();
        cardinals.addAll(game.getNonRomaCardinals());
        if (game.getRomaCardinal() != null && game.getRomaCardinal().isEmpty()) {
            cardinals.add(game.getRomaCardinal());
        }
        Map<String, Integer> cardinalCounts = new HashMap<>();
        for (String cardinal : cardinals) {
            cardinalCounts.put(cardinal, cardinalCounts.getOrDefault(cardinal, 0) + 1);
        }
        int botCardinalCount = cardinalCounts.getOrDefault(bot.getRealm(), 0);
        for (Map.Entry<String, Integer> entry : cardinalCounts.entrySet()) {
            if (!entry.getKey().equals(bot.getRealm()) && entry.getValue() >= botCardinalCount) {
                isUncontestedPapalController = false;
                break;
            }
        }
        return isUncontestedPapalController;
    }
}
