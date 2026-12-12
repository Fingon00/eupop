package ootie.service.turn;

import ootie.game.Game;
import ootie.game.Player;
import ootie.message.MessageHelper;
import ootie.service.action.GetAllActionButtonsService;
import ootie.service.bot.StartBotTurnService;

public class TurnStartService {

    public static void startTurn(Player player, Game game) {
        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), player.getRepresentation() + " started turn.");
        if (player.isBot()) {
            StartBotTurnService.startBotTurn(player, game);
        } else {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    player.getPing() + " it is your turn. Use the buttons to resolve it.",
                    GetAllActionButtonsService.getAllActionsButtons(game, player));
        }
    }
}
