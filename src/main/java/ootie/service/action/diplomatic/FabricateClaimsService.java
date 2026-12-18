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
import software.amazon.awssdk.utils.StringUtils;

public class FabricateClaimsService {

    @ButtonHandler("fabricateClaimsStart")
    public static void fabricateClaimsStart(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = new ArrayList<>();
        Helper.deleteButtons(event);
        for (String area : getAreasPlayerCanClaim(player, game)) {
            buttons.add(Buttons.green("addClaimToArea_" + area, StringUtils.upperCase(area)));
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation()
                        + " use these buttons to add a claim to any areas you wish (each costs 2 diplomatic power) and then end turn.",
                buttons);

        buttons.add(Buttons.red("endTurn", "End turn"));
    }

    @ButtonHandler("addClaimToArea_")
    public static void addClaimToArea(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        if (player.getDiploPower() < 2) {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " you do not have enough diplo power to add any more claims");
            return;
        }
        String area = buttonID.split("_")[1];
        player.getClaims().add(area);
        player.setDiploPower(player.getDiploPower() - 2);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " used 2 Diplo Power (" + (player.getDiploPower() + 2) + " -> "
                        + player.getDiploPower() + ") to add a claim to " + StringUtils.upperCase(area) + ".");
        Helper.deleteTheOneButton(event);
        // TODO: Add ability for any realms in area to use counter-espionage
    }

    public static List<String> getAreasPlayerCanClaim(Player player, Game game) {
        List<String> areas = new ArrayList<>();
        List<String> areasPlayerIsIn = Helper.getAreasInRealm(game, player.getRealm());
        for (String area : areasPlayerIsIn) {
            if (!areas.contains(area)
                    && !player.getClaims().contains(area)
                    && !Helper.doesPlayerOwnAllProvincesInArea(player, area)) {
                areas.add(area);
            }
            AreaModel aM = Mapper.getAreas().get(area);
            for (String border : aM.getBorders()) {
                AreaModel borderM = Mapper.getAreas().get(border);
                if (borderM != null && borderM.getProvinces().size() > 1) {
                    if (!areas.contains(border)
                            && game.getInfluenceInArea(border).size() < 5
                            && !player.getClaims().contains(border)) {
                        areas.add(border);
                    }
                }
            }
        }
        return areas;
    }
}
