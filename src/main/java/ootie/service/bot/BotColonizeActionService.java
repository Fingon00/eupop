package ootie.service.bot;

import java.util.List;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.message.MessageHelper;
import ootie.service.action.administrative.ColonizeService;

@UtilityClass
public class BotColonizeActionService {
    public static boolean colonizeAction(Player bot, Game game) {
        List<String> colonialClaimsConnectedToBotCapital =
                ColonizeService.getColonialClaimsConnectedToCapital(bot, game);
        if (bot.getColonists() > 1 && !colonialClaimsConnectedToBotCapital.isEmpty()) {
            return BotExploreActionService.exploreAction(bot, game);
        } else {
            if (bot.getColonists() > 2) {
                bot.setColonists(bot.getColonists() - 3);
                bot.gainBotPower(1, "removing 3 colonists.");
            } else {
                bot.setColonists(0);
            }
            if (colonialClaimsConnectedToBotCapital.isEmpty()) {
                return false;
            }
            String claimToReplace = colonialClaimsConnectedToBotCapital.getFirst();
            bot.getClaims().remove(claimToReplace);
            bot.getSmallProvinces().add(claimToReplace);
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), bot.getRepresentation() + " has colonized " + claimToReplace);
            return true;
        }
    }
}
