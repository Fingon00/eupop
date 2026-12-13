package ootie.service.action.minor;

import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.helpers.PlayerHelper;
import ootie.message.MessageHelper;

public class ReplenishManpowerService {
    @ButtonHandler("replenishManpower")
    public static void replenishManpower(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = getReplenishManpowerButtons(player);
        if (buttons.isEmpty()) {
            MessageHelper.sendEphemeralMessageToEventChannel(
                    event,
                    player.getRepresentation()
                            + " either you had no manpower to replenish or no military power to pay with.");
        } else {
            PlayerHelper.showActionCards(player);
            MessageHelper.sendMessageToEventChannelWithEphemeralButtons(
                    event,
                    player.getRepresentation() + " use these buttons to replenish the desired amount of manpower.",
                    buttons);
        }
        Helper.deleteTheOneButton(event);
    }

    @ButtonHandler("replenishMP_")
    public static void payLoan(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        player.setDucats(player.getDucats() - 6);
        String amount = buttonID.split("_")[1];
        int iA = Integer.parseInt(amount);
        int mP = iA / 3;
        player.setMilitaryPower(player.getMilitaryPower() - mP);
        player.setManpowerAvailable(iA + player.getManpowerAvailable());
        player.setManpowerExhausted(player.getManpowerExhausted() - iA);
        player.setLoans(player.getLoans() - 1);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " replenished " + amount + " manpower using " + mP + " military power ("
                        + (player.getMilitaryPower() + mP) + " -> " + player.getMilitaryPower() + ").");
        Helper.deleteButtons(event);
    }

    public static List<Button> getReplenishManpowerButtons(Player player) {
        List<Button> buttons = new ArrayList<>();
        for (int x = 1; x < player.getMilitaryPower() + 1; x++) {
            if (player.getManpowerExhausted() < (x - 1) * 3) {
                break; // no further expediture is helpful
            }
            buttons.add(Buttons.green(
                    "replenishMP_" + (x * 3), "Replenish " + (x * 3) + " Manpower using " + x + " Military Power"));
        }
        return buttons;
    }
}
