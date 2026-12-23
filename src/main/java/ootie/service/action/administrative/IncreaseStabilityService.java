package ootie.service.action.administrative;

import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.message.MessageHelper;
import ootie.service.turn.TurnEndService;

public class IncreaseStabilityService {
    @ButtonHandler("increaseStabilityStart")
    public static void increaseStabilityStart(Game game, Player player, ButtonInteractionEvent event) {
        int bonus = 0;
        Helper.deleteButtons(event);
        if (player == game.getPapalController()) {
            bonus++;
        }
        if (player.getIdeas().contains("ADM-Inquisition")) {
            bonus++;
        }
        if ("Orthodox".equalsIgnoreCase(player.getStateReligion())
                && (player.getStability() < 1 && player.getStability() > -2)) {
            bonus++;
        }
        int cost = 5 - bonus - (player.getStability() * -1);
        player.setStability(player.getStability() + 1);
        player.setAdminPower(player.getAdminPower() - cost);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " increased their stability (" + (player.getStability() - 1) + " -> "
                        + player.getStability() + ") using " + cost + " Admin Power (" + (player.getAdminPower() + cost)
                        + " -> " + player.getAdminPower() + ").");
        TurnEndService.endTurn(player, game);
    }
}
