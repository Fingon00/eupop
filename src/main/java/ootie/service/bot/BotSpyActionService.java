package ootie.service.bot;

import java.util.Collections;
import java.util.List;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.message.MessageHelper;

@UtilityClass
public class BotSpyActionService {
    public static boolean spyAction(Player bot, Game game) {
        boolean resolved = false;

        if (!bot.getAtWarWith().isEmpty()) {
            if (!bot.getAtWarPROpponents().isEmpty()) {
                Player pr = bot.selectOpponentForBotAction(bot.getAtWarPROpponents());
                if (pr.getUnrestProvinces().size() > 2) {
                    // TODO: PR rebel-dice resolution is not implemented.
                    resolved = true;
                } else {
                    String town1 = getTownToAddUnrest(pr);
                    if (town1 != null) {
                        String msg = bot.getRepresentation() + " has added 2 unrest to " + pr.getRepresentation()
                                + "'s towns: " + town1;
                        pr.getUnrestProvinces().add(town1);
                        String town2 = getTownToAddUnrest(pr);
                        if (town2 != null) {
                            msg += " and " + town2;
                            pr.getUnrestProvinces().add(town2);
                        }
                        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), msg);
                    }
                }
                resolved = true;
            } else {
                resolved = BotMilitaryActionService.militaryAction(bot, game);
            }
        } else {
            Player pr = bot.selectOpponentForBotAction(bot.getGame().getGamePlayers());
            String town1 = getTownToAddUnrest(pr);
            if (town1 != null) {
                String msg = bot.getRepresentation() + " has added 2 unrest to " + pr.getRepresentation() + "'s towns: "
                        + town1;
                pr.getUnrestProvinces().add(town1);
                String town2 = getTownToAddUnrest(pr);
                if (town2 != null) {
                    msg += " and " + town2;
                    pr.getUnrestProvinces().add(town2);
                }
                MessageHelper.sendMessageToChannel(game.getMainGameChannel(), msg);
            }
            resolved = true;
        }

        return resolved;
    }

    public static String getTownToAddUnrest(Player opponent) {
        List<String> provinces = opponent.getLargeProvinces();
        Collections.sort(provinces);
        List<String> smallProvinces = opponent.getSmallProvinces();
        Collections.sort(smallProvinces);
        provinces.addAll(smallProvinces);
        for (String p : provinces) {
            if (opponent.getUnrestProvinces().contains(p)) {
                continue;
            }
            return p;
        }
        return null;
    }
}
