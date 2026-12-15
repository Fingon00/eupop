package ootie.service.action.diplomatic;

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
import ootie.message.MessageHelper;

public class ForgeAllianceService {
    @ButtonHandler("forgeAllianceStart")
    public static void forgeAllianceStart(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = new ArrayList<>();
        Helper.deleteButtons(event);
        for (String realm : getRealmsPlayerCanAllyWith(player, game)) {
            int cost = Math.max(3, (Helper.getBaseTaxOfRealm(game, realm) + 1) / 2);
            buttons.add(Buttons.green("forgeAllianceWith_" + realm, realm + " (" + cost + ")"));
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose who you want to forge an alliance with",
                buttons);
    }

    @ButtonHandler("forgeAllianceWith_")
    public static void forgeAllianceWith(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String realm = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        int cost = Math.max(3, (Helper.getBaseTaxOfRealm(game, realm) + 1) / 2);
        for (Player p2 : game.getGamePlayers()) {
            if (p2.getAlliances().contains(realm)) {
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(), p2.getPing() + " lost their alliance with " + realm + ".");
                p2.getAlliances().remove(realm);
            }
        }
        player.getAlliances().add(realm);
        player.setDiploPower(player.getDiploPower() - cost);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " forged an alliance with " + realm + " spending " + cost
                        + " Diplo Power (" + (player.getDiploPower() + cost) + " -> " + player.getDiploPower() + ").");
    }

    public static List<String> getRealmsPlayerCanAllyWith(Player player, Game game) {
        List<String> realms = new ArrayList<>();
        int limit = 3;
        if (player.getIdeas().contains("DIP-Cabinet")) {
            limit++;
        }
        if (player.getAlliances().size() == limit) {
            return realms;
        }
        for (String influence : player.getInfluence()) {
            List<String> influenceInArea = game.getInfluenceInArea(influence);
            if (Collections.frequency(influenceInArea, player.getColor()) > 1) {
                for (String realm : Helper.getRealmsInArea(game, influence)) {
                    if (game.getPlayerByRealmOrColor(realm) != null) {
                        continue;
                    }
                    if (realms.contains(realm)) {
                        continue;
                    }
                    if (player.getAlliances().contains(realm)) {
                        continue;
                    }
                    boolean atWar = false;
                    boolean moreInfluence = true;
                    for (Player p2 : game.getGamePlayers()) {
                        if (p2.getAtWarWith().contains(realm)) {
                            atWar = true;
                            break;
                        }
                        if (p2.getAlliances().contains(realm)) {
                            if (Helper.getAllInfluenceInNPRAreas(game, realm, p2)
                                    >= Helper.getAllInfluenceInNPRAreas(game, realm, player)) {
                                moreInfluence = false;
                                break;
                            }
                        }
                    }
                    if (!atWar && moreInfluence) {
                        int diploNeeded = Math.max(3, (Helper.getBaseTaxOfRealm(game, realm) + 1) / 2);
                        if (player.getDiploPower() >= diploNeeded) {
                            boolean hasInfluenceNeeded = true;
                            for (String area : Helper.getAreasInRealm(game, realm)) {
                                List<String> influenceInArea2 = game.getInfluenceInArea(area);
                                if (Collections.frequency(influenceInArea2, player.getColor()) < 2) {
                                    hasInfluenceNeeded = false;
                                    break;
                                }
                            }
                            if (hasInfluenceNeeded) {
                                realms.add(realm);
                            }
                        }
                    }
                }
            }
        }

        return realms;
    }
}
