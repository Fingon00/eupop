package ootie.service.action.minor;

import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.message.MessageHelper;

public class LoanService {

    @ButtonHandler("payLoan")
    public static void payLoan(Game game, Player player, ButtonInteractionEvent event) {
        player.setDucats(player.getDucats() - 6);
        player.setLoans(player.getLoans() - 1);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " paid off 1 loan (" + (player.getLoans() + 1) + " -> " + player.getLoans()
                        + ") using 6 ducats (" + (player.getDucats() + 6) + " -> " + player.getDucats() + ").");
        if (player.getDucats() < 6 || player.getLoans() < 1) {
            Helper.deleteTheOneButton(event);
        }
    }

    @ButtonHandler("takeLoan")
    public static void takeLoan(Game game, Player player, ButtonInteractionEvent event) {
        player.setDucats(player.getDucats() + 5);
        player.setLoans(player.getLoans() + 1);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " took 1 loan (" + (player.getLoans() - 1) + " -> " + player.getLoans()
                        + ") acquiring 5 ducats (" + (player.getDucats() - 5) + " -> " + player.getDucats() + ").");
        if (player.getLoans() > 4 && event != null) {
            Helper.deleteTheOneButton(event);
        }
    }
}
