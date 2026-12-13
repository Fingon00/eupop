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
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.CharacterModel;

public class AppointLeaderService {
    @ButtonHandler("appointLeader")
    public static void appointLeader(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = getLeadersOrAdvisorsToAppoint(player);
        if (buttons.isEmpty()) {
            MessageHelper.sendEphemeralMessageToEventChannel(
                    event, player.getRepresentation() + " no valid advisor or leader you could afford was found.");
        } else {
            PlayerHelper.showActionCards(player);
            MessageHelper.sendMessageToEventChannelWithEphemeralButtons(
                    event, player.getRepresentation() + " use these buttons to appoint a leader or advisor.", buttons);
        }
    }

    @ButtonHandler("appointCharacter")
    public static void appointCharacter(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String acNStuff =
                buttonID.replace("appointCharacter_", "").replace("_ruler", "").replace("_reassign", "");
        boolean ruler = buttonID.contains("ruler");
        boolean reassign = buttonID.contains("reassign");
        boolean army1 = buttonID.contains("army1");
        boolean army2 = buttonID.contains("army2");
        boolean army3 = buttonID.contains("army3");
        boolean fleet = buttonID.contains("fleet");
        String ac = acNStuff.replace("_army1", "")
                .replace("_army3", "")
                .replace("_army2", "")
                .replace("_fleet", "");
        CharacterModel character = Mapper.getCharacters().get(ac);
        if (character != null) {
            PlayerHelper.showActionCard(ac, player);
            if (character.isAdvisor()) {
                player.setDucats(player.getDucats() - character.getCost());
                if (character.getMilitaryPower() > 0) {
                    player.setMilitaryAdvisor(ac);
                }
                if (character.getDiploPower() > 0) {
                    player.setDiploAdvisor(ac);
                }
                if (character.getAdminPower() > 0) {
                    player.setAdminAdvisor(ac);
                }
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " appointed an advisor (" + character.getAutoCompleteName()
                                + ") using " + character.getCost() + " ducats ("
                                + (player.getDucats() + character.getCost()) + " -> " + player.getDucats() + ").");
            } else {
                if (ruler) {
                    player.setRuler(ac);
                    MessageHelper.sendMessageToChannel(
                            player.getActionsChannel(),
                            player.getRepresentation() + " appointed a new ruler (" + character.getAutoCompleteName()
                                    + ").");
                } else {
                    if (reassign) {
                        if (ac.equalsIgnoreCase(player.getArmy1().getLeader())) {
                            player.getArmy1().setLeader(null);
                        }
                        if (ac.equalsIgnoreCase(player.getArmy2().getLeader())) {
                            player.getArmy2().setLeader(null);
                        }
                        if (ac.equalsIgnoreCase(player.getArmy3().getLeader())) {
                            player.getArmy3().setLeader(null);
                        }
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " re-assigned " + character.getAutoCompleteName()
                                        + " away from their current position.");
                    } else {
                        player.setMilitaryPower(player.getMilitaryPower() - character.getCost());
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " paid " + character.getCost() + " military power ("
                                        + (player.getMilitaryPower() + character.getCost()) + " -> "
                                        + player.getMilitaryPower() + ").");
                    }
                    if (army1) {
                        player.getArmy1().setLeader(ac);
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " assigned " + character.getAutoCompleteName()
                                        + " as general of army 1.");
                    }
                    if (army2) {
                        player.getArmy2().setLeader(ac);
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " assigned " + character.getAutoCompleteName()
                                        + " as general of army 2.");
                    }
                    if (army3) {
                        player.getArmy3().setLeader(ac);
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " assigned " + character.getAutoCompleteName()
                                        + " as general of army 3.");
                    }
                    if (fleet) {
                        player.getFleet().setLeader(ac);
                        MessageHelper.sendMessageToChannel(
                                player.getActionsChannel(),
                                player.getRepresentation() + " assigned " + character.getAutoCompleteName()
                                        + " as admiral of their fleet.");
                    }
                }
            }
            List<Button> buttons = getLeadersOrAdvisorsToAppoint(player);
            if (buttons.isEmpty()) {
                Helper.deleteButtons(event);
            } else {
                event.getMessage()
                        .editMessage(event.getMessage().getContentRaw())
                        .setComponents(Helper.getMessageComponentTree(buttons))
                        .queue();
            }
        } else {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(), "Could not parse which character was " + ac + ". Report to Fin");
        }
    }

    public static List<Button> getLeadersOrAdvisorsToAppoint(Player player) {
        List<Button> buttons = new ArrayList<>();
        for (String ac : player.getActionCards()) {
            CharacterModel character = Mapper.getCharacters().get(ac);
            if (character != null) {
                if (character.isAdvisor()) {
                    if (player.getDucats() >= character.getCost()) {
                        buttons.add(Buttons.green("appointCharacter_" + ac, character.getAutoCompleteName()));
                    }
                } else {
                    if (player.getRuler() == null
                            || player.getRuler().isEmpty()
                            || player.getRuler().equalsIgnoreCase("Aid-1")
                            || player.getRuler().equalsIgnoreCase("007-1")) {
                        buttons.add(Buttons.green(
                                "appointCharacter_" + ac + "_ruler",
                                "Appoint " + character.getAutoCompleteName() + " as Ruler"));
                    }
                    if (player.getMilitaryPower() >= character.getCost()) {
                        buttons.add(Buttons.green(
                                "appointCharacter_" + ac + "_army1",
                                "Appoint " + character.getAutoCompleteName() + " as Army 1 General"));
                        buttons.add(Buttons.green(
                                "appointCharacter_" + ac + "_army2",
                                "Appoint " + character.getAutoCompleteName() + " as Army 2 General"));
                        buttons.add(Buttons.green(
                                "appointCharacter_" + ac + "_army3",
                                "Appoint " + character.getAutoCompleteName() + " as Army 3 General"));
                        buttons.add(Buttons.green(
                                "appointCharacter_" + ac + "_fleet",
                                "Appoint " + character.getAutoCompleteName() + " as Admiral"));
                    }
                }
            }
        }
        if (player.getArmy1().getLeader() != null) {
            String ac = player.getArmy1().getLeader();
            CharacterModel character = Mapper.getCharacters().get(ac);
            if (character != null) {
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army2_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 2 General"));
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army3_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 3 General"));
            }
        }
        if (player.getArmy2().getLeader() != null) {
            String ac = player.getArmy2().getLeader();
            CharacterModel character = Mapper.getCharacters().get(ac);
            if (character != null) {
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army1_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 1 General"));
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army3_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 3 General"));
            }
        }
        if (player.getArmy3().getLeader() != null) {
            String ac = player.getArmy3().getLeader();
            CharacterModel character = Mapper.getCharacters().get(ac);
            if (character != null) {
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army1_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 1 General"));
                buttons.add(Buttons.green(
                        "appointCharacter_" + ac + "_army2_reassign",
                        "Re-assign " + character.getAutoCompleteName() + " as Army 2 General"));
            }
        }

        return buttons;
    }
}
