package ootie.service.action.administrative;

import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.RealmModel;
import ootie.service.unrest.UnrestService;
import org.apache.commons.lang3.StringUtils;

public class ConvertAreaService {

    @ButtonHandler("convertAreaStart")
    public static void convertAreaStart(Game game, Player player, ButtonInteractionEvent event) {
        int bonus = 0;
        if (player.getIdeas().contains("ADM-Inquisition")) {
            bonus++;
        }
        if (player.getDucats() + bonus < 3 || player.getAdminPower() + bonus < 2) {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    "You do not have enough resources to do this action (need 2 admin power and 3 ducats).");
            return;
        }
        Helper.deleteButtons(event);
        List<Button> buttons = new ArrayList<>();
        for (String area : getAreasToConvert(player, game)) {
            buttons.add(Buttons.green("convertArea_" + area, StringUtils.upperCase(area)));
        }
        player.setDucats(player.getDucats() - 3 + bonus);
        player.setAdminPower(player.getAdminPower() - 2 + bonus);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " is converting an area using " + (2 - bonus) + " administrative power ("
                        + (player.getAdminPower() + (2 - bonus)) + " -> " + player.getAdminPower() + ") and "
                        + (3 - bonus) + " ducats ("
                        + (player.getDucats() + (3 - bonus)) + " -> " + player.getDucats() + ").");
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(), "Use buttons to decide which area to convert.", buttons);
    }

    @ButtonHandler("convertArea_")
    public static void convertArea(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String area = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        game.getConvertedAreas().put(area, player.getStateReligion());
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " converted " + StringUtils.upperCase(area) + " to "
                        + player.getStateReligion() + ".");
        AreaModel aM = Mapper.getAreas().get(area);
        List<Button> buttons = new ArrayList<>();
        for (String prov : aM.getProvinces()) {
            if (player.getAllProvinces(false).contains(prov)
                    && !player.getUnrestProvinces().contains(prov)) {
                buttons.add(Buttons.red("addConvertAreaUnrest_" + prov, StringUtils.capitalize(prov)));
            }
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(), "Use buttons to decide which province to add unrest to.", buttons);
    }

    @ButtonHandler("addConvertAreaUnrest_")
    public static void addConvertAreaUnrest(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String province = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " added unrest to " + StringUtils.capitalize(province)
                        + " and will now roll unrest in this area.");
        UnrestService.rollUnrest(player, Helper.getAreaByProvince(province).getId());
        List<Button> buttons = new ArrayList<>();
        buttons.add(Buttons.red("endTurn", "End turn"));
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation()
                        + " use this button to end turn after resolving the unrest results (if any).",
                buttons);
    }

    public static List<String> getAreasToConvert(Player player, Game game) {
        List<String> areas = new ArrayList<>();
        for (String province : player.getAllProvinces(false)) {
            AreaModel areaM = Helper.getAreaByProvince(province);
            if (areaM != null) {
                String aiD = areaM.getID();
                if (areas.contains(aiD)) {
                    continue;
                }
                String areaReligion = areaM.getStartingReligion1444();
                if (game.getConvertedAreas().containsKey(aiD)) {
                    areaReligion = game.getConvertedAreas().get(aiD);
                }
                if (player.getStateReligion().equalsIgnoreCase(areaReligion)) {
                    continue;
                }
                boolean allControlled = true;
                for (String prov : areaM.getProvinces()) {
                    if (player.getAllProvinces(true).contains(prov)) {
                        continue;
                    }
                    String realm = Helper.getRealmOfProvinceOwner(game, prov);
                    Player p2 = game.getPlayerByRealmOrColor(realm);
                    if (p2 != null) {
                        if (!p2.getStateReligion().equalsIgnoreCase(player.getStateReligion())) {
                            allControlled = false;
                            break;
                        }
                    } else {
                        RealmModel rM = Mapper.getRealms().get(realm);
                        if (!rM.getStartingReligion1444().equalsIgnoreCase(player.getStateReligion())) {
                            allControlled = false;
                            break;
                        }
                    }
                }
                if (allControlled) {
                    areas.add(aiD);
                }
            }
        }
        return areas;
    }
}
