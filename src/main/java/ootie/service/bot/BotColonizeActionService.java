package ootie.service.bot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.SeazoneModel;

@UtilityClass
public class BotColonizeActionService {
    public static boolean colonizeAction(Player bot, Game game) {
        List<String> colonialClaimsConnectedToBotCapital = getColonialClaimsConnectedToBotCapital(bot, game);
        if (bot.getColonists() > 1 && !colonialClaimsConnectedToBotCapital.isEmpty()) {
            return BotExploreActionService.exploreAction(bot, game);
        } else {
            if (bot.getColonists() > 2) {
                bot.setColonists(bot.getColonists() - 3);
                bot.gainBotPower(1, "removing 3 colonists.");
            } else {
                bot.setColonists(0);
            }
            String claimToReplace = colonialClaimsConnectedToBotCapital.get(0);
            bot.getClaims().remove(claimToReplace);
            bot.getSmallProvinces().add(claimToReplace);
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), bot.getRepresentation() + " has colonized " + claimToReplace);
            return true;
        }
    }

    public static List<String> getColonialClaims(Player bot, Game game) {
        List<String> colonialClaims = new ArrayList<>();
        for (String territory : game.getUnoccupiedTerritories()) {
            if (bot.getClaims().contains(territory)) {
                colonialClaims.add(territory);
            }
        }
        return colonialClaims;
    }

    public static List<String> getColonialClaimsConnectedToBotCapital(Player bot, Game game) {
        List<String> colonialClaims = getColonialClaims(bot, game);
        List<String> colonialClaimsConnectedToBotCapital = new ArrayList<>();
        for (String claim : colonialClaims) {
            if (isColonialClaimConnectedToBotCapital(bot, game, claim, new ArrayList<>())) {
                colonialClaimsConnectedToBotCapital.add(claim);
            }
        }
        Collections.sort(colonialClaimsConnectedToBotCapital);
        return colonialClaimsConnectedToBotCapital;
    }

    public static boolean isColonialClaimConnectedToBotCapital(
            Player bot, Game game, String claim, List<String> visitedClaims) {
        if (visitedClaims.contains(claim)) {
            return false;
        }
        visitedClaims.add(claim);
        AreaModel areaModel = Helper.getAreaByProvince(claim);
        List<String> borders = new ArrayList<>();
        if (areaModel == null) {
            SeazoneModel seazoneModel = Mapper.getSeazones().get(claim);
            borders = seazoneModel.getBorders();
        } else {
            borders = areaModel.getBorders();
        }
        for (String adjacentArea : borders) {
            if (Mapper.getSeazones().keySet().contains(adjacentArea)) {
                if (bot.getLightShips().containsKey(adjacentArea)) {
                    return isColonialClaimConnectedToBotCapital(bot, game, adjacentArea, visitedClaims);
                }
            } else {
                AreaModel adjacentAreaModel = Mapper.getAreas().get(adjacentArea);
                if (adjacentAreaModel == Helper.getAreaByProvince(bot.getCapital())) {
                    return true;
                }
                for (String prov : adjacentAreaModel.getProvinces()) {
                    if (bot.getAllProvinces().contains(prov)) {
                        return isColonialClaimConnectedToBotCapital(bot, game, adjacentArea, visitedClaims);
                    }
                }
            }
        }

        return false;
    }
}
