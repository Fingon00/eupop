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
        int loanAmount = 6;
        if (player.getIdeas().contains("ADM-National-Bank")) {
            loanAmount = 9;
        }
        player.setDucats(player.getDucats() - loanAmount);
        player.setLoans(player.getLoans() - 1);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " paid off 1 loan (" + (player.getLoans() + 1) + " -> " + player.getLoans()
                        + ") using " + loanAmount + " ducats (" + (player.getDucats() + loanAmount) + " -> "
                        + player.getDucats() + ").");
        if (player.getDucats() < loanAmount || player.getLoans() < 1) {
            Helper.deleteTheOneButton(event);
        }
    }

    @ButtonHandler("takeLoan")
    public static void takeLoan(Game game, Player player, ButtonInteractionEvent event) {
        int loanAmount = 5;
        if (player.getIdeas().contains("ADM-National-Bank")) {
            loanAmount = 8;
        }
        player.setDucats(player.getDucats() + loanAmount);
        player.setLoans(player.getLoans() + 1);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " took 1 loan (" + (player.getLoans() - 1) + " -> " + player.getLoans()
                        + ") acquiring " + loanAmount + " ducats (" + (player.getDucats() - loanAmount) + " -> "
                        + player.getDucats() + ").");
        if (player.getLoans() > 4 && event != null) {
            Helper.deleteTheOneButton(event);
        }
    }
}
