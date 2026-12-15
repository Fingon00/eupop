package ootie.service.bot;

import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.model.AreaModel;
import ootie.service.turn.TurnEndService;

@UtilityClass
public class BotSiegeActionService {
    public static void siegeAction(Player bot, Game game) {
        // TODO figure out how to siege, calculate 3 tax value

        boolean hasTownsWithUnrestOrRebelsInArea = false;
        for (String prov : bot.getUnrestProvinces()) {
            AreaModel area = Helper.getAreaByProvince(prov);
            if (area.getAlias().equalsIgnoreCase(bot.getArmy1().getLocation())) {
                hasTownsWithUnrestOrRebelsInArea = true;
            }
        }
        for (String prov : bot.getRebelSiegedProvinces()) {
            AreaModel area = Helper.getAreaByProvince(prov);
            if (area.getAlias().equalsIgnoreCase(bot.getArmy1().getLocation())) {
                hasTownsWithUnrestOrRebelsInArea = true;
            }
        }
        if (bot.getAtWarWith().isEmpty() && !hasTownsWithUnrestOrRebelsInArea) {
            bot.getArmy1().setLocation(null);
        }
        TurnEndService.endTurn(bot, game);
    }

    public static boolean canBotSiegeHere(Player bot, Game game) {
        if (bot.getArmy1().getLocation() == null) {
            return false;
        }
        AreaModel areaM = Mapper.getAreas().get(bot.getArmy1().getLocation());
        for (Player p2 : game.getGamePlayers()) {
            if (p2 == bot) {
                continue;
            }
            if (p2.getSingularInfantry().contains(areaM.getId())
                    || areaM.getId().equalsIgnoreCase(p2.getArmy1().getLocation())
                    || areaM.getId().equalsIgnoreCase(p2.getArmy2().getLocation())
                    || areaM.getId().equalsIgnoreCase(p2.getArmy3().getLocation())) {
                return false;
            }
        }
        if (game.getRebels().contains(areaM.getId())) {
            return false;
        }
        for (String prov : areaM.getProvinces()) {
            if (!bot.getAllProvinces(false).contains(prov)
                    && !bot.getOccupiedProvinces().contains(prov)) {
                return true;
            }
        }
        return false;
    }
}
