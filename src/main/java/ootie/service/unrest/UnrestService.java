package ootie.service.unrest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
import ootie.service.action.minor.LoanService;
import ootie.service.emoji.DiceEmojis;
import software.amazon.awssdk.utils.StringUtils;

public class UnrestService {
    public static void rollUnrest(Player player, String area) {
        AreaModel aM = Mapper.getAreas().get(area);
        if (area != null) {
            int count = 0;
            for (String prov : aM.getProvinces()) {
                if (player.getUnrestProvinces().contains(prov)) {
                    count++;
                }
            }
            String msg = player.getRepresentation() + " rolled " + count + " rebel dice and got the following: \n";
            List<String> results = new ArrayList<>();
            List<Integer> numbers = new ArrayList<>();
            for (int x = 0; x < count; x++) {
                int result = ThreadLocalRandom.current().nextInt(1, 7);
                results.add(DiceEmojis.getDieEmoji("rebel", result));
                numbers.add(result);
            }
            MessageHelper.sendMessageToChannel(player.getActionsChannel(), msg + String.join(" ", results));
            for (Integer number : numbers) {
                handleRebelResult(player, number, aM);
            }
        } else {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(), "Could not find an area by the label of " + area);
        }
    }

    @ButtonHandler("loseMonarchPower_")
    public static void loseMonarchPower(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String power = buttonID.split("_")[1];
        switch (power) {
            case "diplo" -> {
                player.setDiploPower(player.getDiploPower() - 1);
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " lose 1 Diplomatic power (" + (player.getDiploPower() + 1)
                                + " -> " + player.getDiploPower() + ").");
            }
            case "admin" -> {
                player.setAdminPower(player.getAdminPower() - 1);
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " lose 1 Administrative power (" + (player.getAdminPower() + 1)
                                + " -> " + player.getAdminPower() + ").");
            }
            case "military" -> {
                player.setMilitaryPower(player.getMilitaryPower() - 1);
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " lose 1 Military power (" + (player.getMilitaryPower() + 1)
                                + " -> " + player.getMilitaryPower() + ").");
            }
        }
        Helper.deleteButtons(event);
    }

    public static void handleRebelResult(Player player, int result, AreaModel aM) {
        List<Button> buttons = new ArrayList<>();
        switch (result) {
            case 1 -> {
                if (player.getManpowerAvailable() > 0) {
                    player.setManpowerAvailable(player.getManpowerAvailable() - 1);
                    MessageHelper.sendMessageToChannel(
                            player.getActionsChannel(),
                            player.getRepresentation() + " exhausted 1 manpower (" + (player.getManpowerAvailable() + 1)
                                    + " -> " + player.getManpowerAvailable() + ") due to the rebels.");
                } else {
                    handleLosing2Coins(player);
                }
            }
            case 2 -> {
                // TODO: handle losing a unit
            }
            case 3 -> {
                if (player.getAdminPower() > 0) {
                    buttons.add(Buttons.green("loseMonarchPower_admin", "Administrative Power"));
                }
                if (player.getDiploPower() > 0) {
                    buttons.add(Buttons.blue("loseMonarchPower_diplo", "Diplomatic Power"));
                }
                if (player.getMilitaryPower() > 0) {
                    buttons.add(Buttons.red("loseMonarchPower_military", "Military Power"));
                }

                if (buttons.isEmpty()) {
                    handleLosing2Coins(player);
                } else {
                    MessageHelper.sendMessageToChannel(
                            player.getActionsChannel(),
                            player.getRepresentation() + " choose which monarch power you want to lose.",
                            buttons);
                }
            }
            case 4 -> {
                // nothing needs to be done
            }
            case 5 -> {
                handleLosing2Coins(player);
            }
            case 6 -> {
                handleLosingAnUnrestInAnArea(player, aM);
            }
        }
    }

    public static void handleLosingAnUnrestInAnArea(Player player, AreaModel aM) {
        List<Button> buttons = new ArrayList<>();
        for (String prov : aM.getProvinces()) {
            if (player.getUnrestProvinces().contains(prov)) {
                buttons.add(Buttons.green("removeUnrest_" + prov, StringUtils.capitalize(prov)));
            }
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose which province you want to remove unrest from.",
                buttons);
    }

    @ButtonHandler("removeUnrest_")
    public static void removeUnrest(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String prov = buttonID.split("_")[1];
        player.getUnrestProvinces().remove(prov);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " choose removed unrest from " + StringUtils.capitalize(prov) + ".");
        Helper.deleteButtons(event);
    }

    public static void handleLosing2Coins(Player player) {
        if (player.getDucats() > 1) {
            player.setDucats(player.getDucats() - 2);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " paid 2 ducats (" + (player.getDucats() + 2) + " -> "
                            + player.getDucats() + ") due to the rebels.");
        } else {
            if (player.getLoans() < 5) {
                LoanService.takeLoan(null, player, null);
                handleLosing2Coins(player);
            } else {
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(), player.getRepresentation() + " is bankrupt, which is still TODO:.");
            }
        }
    }
}
