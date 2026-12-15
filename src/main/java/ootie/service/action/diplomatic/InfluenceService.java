package ootie.service.action.diplomatic;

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
import ootie.service.turn.TurnEndService;
import software.amazon.awssdk.utils.StringUtils;

public class InfluenceService {

    @ButtonHandler("influenceStart")
    public static void influenceStart(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = new ArrayList<>();
        Helper.deleteButtons(event);

        int maxInfluence = player.getDiploPower() + player.getDucats() / 3;
        for (int x = 1; x < maxInfluence + 1; x++) {
            buttons.add(Buttons.green("getXInfluence_" + x, "" + x));
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose how many influence cubes you wish to buy.",
                buttons);
    }

    @ButtonHandler("getXInfluence_")
    public static void getXInfluence(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String influenceAmount = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        Integer influence = Integer.parseInt(influenceAmount);

        for (int y = 0; y < influence; y++) {
            List<Button> buttons = new ArrayList<>();
            for (String area : getAreasPlayerCanInfluence(player, game)) {
                buttons.add(Buttons.green(
                        "influenceArea_" + area,
                        StringUtils.upperCase(area) + " ("
                                + (5 - game.getInfluenceInArea(area).size()) + ")"));
            }
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation()
                            + " use these buttons to add 1 influence cube to an area. Reminder that areas can have at most 5 influence cubes, and you can place at most 2 cubes in any single area on this turn. The remaining room is listed in ().",
                    buttons);
        }

        List<Button> buttons = new ArrayList<>();
        for (int x = 1; x < influence + 1; x++) {
            if (player.getDucats() / 3 + x > influence && player.getDiploPower() - x >= 0) {
                buttons.add(Buttons.blue(
                        "payInfluence_" + x + "_" + ((influence - x) * 3),
                        x + " Diplo Power and " + ((influence - x) * 3) + " Ducats"));
            }
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation()
                        + " choose how to pay for the influence action after you finish placing influence cubes.",
                buttons);
    }

    @ButtonHandler("payInfluence_")
    public static void payInfluence(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String dP = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        Integer diploPower = Integer.parseInt(dP);
        String du = buttonID.split("_")[2];
        int ducats = Integer.parseInt(du);
        player.setDucats(player.getDucats() - ducats);
        player.setDiploPower(player.getDiploPower() - diploPower);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " used " + ducats + " ducats ("
                        + (player.getDucats() + ducats) + " -> " + player.getDucats() + ") and " + diploPower
                        + " Diplo Power (" + (player.getDiploPower() + diploPower) + " -> " + player.getDiploPower()
                        + ").");
        TurnEndService.endTurn(player, game);
    }

    public static List<String> getAreasPlayerCanInfluence(Player player, Game game) {
        List<String> areas = new ArrayList<>();
        List<String> areasPlayerIsIn = Helper.getAreasInRealm(game, player.getRealm());
        areasPlayerIsIn.addAll(player.getInfluence());
        // TODO: Add areas of player royal marriages and alliances and vassals
        for (String area : areasPlayerIsIn) {
            if (!areas.contains(area) && game.getInfluenceInArea(area).size() < 5) {
                areas.add(area);
            }
            AreaModel aM = Mapper.getAreas().get(area);
            for (String border : aM.getBorders()) {
                AreaModel borderM = Mapper.getAreas().get(border);
                if (borderM != null && borderM.getProvinces().size() > 1) {
                    if (!areas.contains(border)
                            && game.getInfluenceInArea(border).size() < 5) {
                        areas.add(border);
                    }
                }
            }
        }

        return areas;
    }
}
