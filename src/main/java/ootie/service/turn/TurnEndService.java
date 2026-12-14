package ootie.service.turn;

import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.message.MessageHelper;

public class TurnEndService {
    @ButtonHandler("endTurn")
    public static void endTurnButton(Player player, Game game, ButtonInteractionEvent event) {
        Helper.deleteButtons(event);
        endTurn(player, game);
    }

    public static void endTurn(Player player, Game game) {
        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), player.getRepresentation() + " ended turn.");
        Player nextPlayer = game.getNextPlayer(player);
        TurnStartService.startTurn(nextPlayer, game);
    }
}
