package ootie.service.action.administrative;

import java.util.ArrayList;
import java.util.Collections;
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
import ootie.model.SeazoneModel;
import ootie.service.turn.TurnEndService;
import software.amazon.awssdk.utils.StringUtils;

public class ColonizeService {
    @ButtonHandler("colonizeStart")
    public static void colonizeStart(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = new ArrayList<>();
        Helper.deleteButtons(event);
        for (String claim : getColonialClaimsConnectedToCapital(player, game)) {
            buttons.add(Buttons.green("colonize_" + claim, StringUtils.capitalize(claim)));
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose which claim you wish to colonize.",
                buttons);
    }

    @ButtonHandler("colonize_")
    public static void colonize(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String province = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        player.getSmallProvinces().add(province);
        player.getClaims().remove(province);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " colonized " + StringUtils.capitalize(province) + ".");
        List<Button> buttons = new ArrayList<>();
        int threshold = 4;
        if (player.getIdeas().contains("ADM-Colonization-Policy")) {
            threshold--;
        }
        for (int x = 0; x < threshold + 1; x++) {
            if (player.getColonists() + x > threshold - 1 && player.getAdminPower() - x >= 0) {
                buttons.add(
                        Buttons.green("payColonize_" + x, (threshold - x) + " Colonists and " + x + " Admin Power"));
            }
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose how to pay for the colonization action.",
                buttons);
    }

    @ButtonHandler("payColonize_")
    public static void payColonize(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String x = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        Integer adminPower = Integer.parseInt(x);
        int threshold = 4;
        if (player.getIdeas().contains("ADM-Colonization-Policy")) {
            threshold--;
        }
        int colonists = threshold - adminPower;
        player.setColonists(player.getColonists() - colonists);
        player.setAdminPower(player.getAdminPower() - adminPower);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " used " + (threshold - adminPower) + " colonists ("
                        + (player.getColonists() + colonists) + " -> " + player.getColonists() + ") and " + adminPower
                        + " Admin Power (" + (player.getAdminPower() + adminPower) + " -> " + player.getAdminPower()
                        + ").");
        TurnEndService.endTurn(player, game);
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

    public static List<String> getColonialClaimsConnectedToCapital(Player bot, Game game) {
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
                    if (bot.getAllProvinces(false).contains(prov)) {
                        return isColonialClaimConnectedToBotCapital(bot, game, adjacentArea, visitedClaims);
                    }
                }
            }
        }
        return false;
    }
}
