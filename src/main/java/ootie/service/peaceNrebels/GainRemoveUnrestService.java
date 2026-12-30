package ootie.service.peaceNrebels;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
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
import ootie.model.IdeaModel;
import org.apache.commons.lang3.StringUtils;

public class GainRemoveUnrestService {

    private static final String PHASE_STAGE_KEY = "gainRemoveUnrestStage";
    private static final String PHASE_STAGE = "resolving";

    public static void gainRemoveUnrest(Game game) {
        if (PHASE_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))) {
            return;
        }
        game.setStoredValue(PHASE_STAGE_KEY, PHASE_STAGE);

        for (Player player : game.getGamePlayers()) {
            int unrestToAdd = player.getAtWarWith().isEmpty() ? 0 : 2;
            int unrestToRemove = 0;
            if (player.isBot()) {
                int administrativeIdeas = countAdministrativeIdeas(player);
                if (administrativeIdeas >= 3) {
                    unrestToRemove = 2;
                } else if (administrativeIdeas >= 1) {
                    unrestToRemove = 1;
                }
            } else {
                if (player.getStability() <= -2) {
                    unrestToAdd++;
                }
                if (player.getStability() >= 2) {
                    unrestToRemove = 1;
                }
            }

            player.setGainRemoveUnrestAddRemainingThisPhase(unrestToAdd);
            player.setGainRemoveUnrestRemoveRemainingThisPhase(unrestToRemove);
            player.setResolvedGainRemoveUnrestThisPhase(false);

            if (player.isBot()) {
                resolveBotUnrest(game, player);
            } else {
                promptForPendingUnrestChoices(game, player);
            }
        }

        finishIfAllPlayersResolved(game);
    }

    private static int countAdministrativeIdeas(Player player) {
        int count = 0;
        for (String ideaID : player.getIdeas()) {
            IdeaModel idea = Mapper.getIdeas().get(ideaID);
            if (idea != null && "administrative".equalsIgnoreCase(idea.getType())) {
                count++;
            }
        }
        return count;
    }

    private static void resolveBotUnrest(Game game, Player bot) {
        int requiredWarUnrest = bot.getAtWarWith().isEmpty() ? 0 : 2;
        int added = 0;
        while (added < bot.getGainRemoveUnrestAddRemainingThisPhase()) {
            List<String> candidates = getProvincesInPriorityOrder(bot, false);
            if (candidates.isEmpty()) {
                break;
            }
            bot.getUnrestProvinces().add(candidates.getFirst());
            added++;
        }
        bot.setGainRemoveUnrestAddRemainingThisPhase(0);
        if (added > 0) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " added unrest to " + added + " province(s) due to being at war.");
        }
        if (added < requiredWarUnrest) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " had fewer than 2 eligible provinces for war unrest.");
        }

        int removed = 0;
        while (removed < bot.getGainRemoveUnrestRemoveRemainingThisPhase()) {
            List<String> candidates = getProvincesInPriorityOrder(bot, true);
            if (candidates.isEmpty()) {
                break;
            }
            bot.getUnrestProvinces().remove(candidates.getFirst());
            removed++;
        }
        bot.setGainRemoveUnrestRemoveRemainingThisPhase(0);
        if (removed > 0) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " removed unrest from " + removed
                            + " province(s) due to its Administrative Ideas.");
        }
        bot.setResolvedGainRemoveUnrestThisPhase(true);
    }

    private static List<String> getProvincesInPriorityOrder(Player player, boolean mustHaveUnrest) {
        List<String> provinces = new ArrayList<>(new LinkedHashSet<>(player.getLargeProvinces()));
        provinces.addAll(new LinkedHashSet<>(player.getSmallProvinces()));
        provinces = provinces.stream()
                .filter(province -> mustHaveUnrest
                        ? player.getUnrestProvinces().contains(province)
                        : !player.getUnrestProvinces().contains(province))
                .distinct()
                .sorted(Comparator.comparing(
                                (String province) -> !player.getLargeProvinces().contains(province))
                        .thenComparing(String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new ArrayList<>(provinces);
    }

    private static void promptForPendingUnrestChoices(Game game, Player player) {
        if (player.getGainRemoveUnrestAddRemainingThisPhase() > 0) {
            promptForUnrestAddition(game, player);
        }
        if (player.getGainRemoveUnrestAddRemainingThisPhase() == 0) {
            promptForUnrestRemoval(game, player);
        }
        updateResolvedStatus(player);
    }

    private static void promptForUnrestAddition(Game game, Player player) {
        if (player.getGainRemoveUnrestAddRemainingThisPhase() > 0) {
            List<String> availableProvinces = getProvincesInPriorityOrder(player, false);
            if (availableProvinces.isEmpty()) {
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(),
                        player.getRepresentation() + " has no province available for required unrest.");
                player.setGainRemoveUnrestAddRemainingThisPhase(0);
            } else {
                List<Button> buttons = availableProvinces.stream()
                        .map(province -> Buttons.red(
                                player.getRealmCheckerPrefix() + "gainRemoveUnrestAdd~" + province,
                                StringUtils.capitalize(province)))
                        .toList();
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " must add unrest to a province. "
                                + player.getGainRemoveUnrestAddRemainingThisPhase() + " addition(s) remaining.",
                        buttons);
            }
        }
    }

    private static void promptForUnrestRemoval(Game game, Player player) {
        if (player.getGainRemoveUnrestRemoveRemainingThisPhase() > 0) {
            List<String> provinces = getProvincesInPriorityOrder(player, true);
            if (provinces.isEmpty()) {
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(), player.getRepresentation() + " has no unrest to remove.");
                player.setGainRemoveUnrestRemoveRemainingThisPhase(0);
            } else {
                List<Button> buttons = provinces.stream()
                        .map(province -> Buttons.green(
                                player.getRealmCheckerPrefix() + "gainRemoveUnrestRemove~" + province,
                                StringUtils.capitalize(province)))
                        .toList();
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " may remove unrest from a province.",
                        buttons);
            }
        }
    }

    @ButtonHandler("gainRemoveUnrestAdd~")
    public static void addUnrest(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String province = buttonID.substring("gainRemoveUnrestAdd~".length());
        String error = null;
        synchronized (game) {
            if (!isPhaseActive(game, player) || player.getGainRemoveUnrestAddRemainingThisPhase() <= 0) {
                error = "You have no remaining unrest to add in this step.";
            } else if (!getProvincesInPriorityOrder(player, false).contains(province)) {
                error = "That province is no longer available for unrest.";
            } else {
                player.getUnrestProvinces().add(province);
                player.setGainRemoveUnrestAddRemainingThisPhase(player.getGainRemoveUnrestAddRemainingThisPhase() - 1);
                updateResolvedStatus(player);
            }
        }
        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                player.getRepresentation() + " added unrest to " + StringUtils.capitalize(province) + ".");
        promptForPendingUnrestChoices(game, player);
        finishIfAllPlayersResolved(game);
    }

    @ButtonHandler("gainRemoveUnrestRemove~")
    public static void removeUnrest(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String province = buttonID.substring("gainRemoveUnrestRemove~".length());
        String error = null;
        synchronized (game) {
            if (!isPhaseActive(game, player) || player.getGainRemoveUnrestRemoveRemainingThisPhase() <= 0) {
                error = "You have no remaining unrest to remove in this step.";
            } else if (!getProvincesInPriorityOrder(player, true).contains(province)) {
                error = "That province no longer has unrest that you can remove.";
            } else {
                player.getUnrestProvinces().remove(province);
                player.setGainRemoveUnrestRemoveRemainingThisPhase(
                        player.getGainRemoveUnrestRemoveRemainingThisPhase() - 1);
                updateResolvedStatus(player);
            }
        }
        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                player.getRepresentation() + " removed unrest from " + StringUtils.capitalize(province) + ".");
        promptForUnrestRemoval(game, player);
        updateResolvedStatus(player);
        finishIfAllPlayersResolved(game);
    }

    private static boolean isPhaseActive(Game game, Player player) {
        return PHASE_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))
                && !player.isBot()
                && !player.isResolvedGainRemoveUnrestThisPhase();
    }

    private static void updateResolvedStatus(Player player) {
        player.setResolvedGainRemoveUnrestThisPhase(player.getGainRemoveUnrestAddRemainingThisPhase() == 0
                && player.getGainRemoveUnrestRemoveRemainingThisPhase() == 0);
    }

    private static void finishIfAllPlayersResolved(Game game) {
        synchronized (game) {
            if (!PHASE_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))
                    || game.getGamePlayers().stream()
                            .anyMatch(player -> !player.isResolvedGainRemoveUnrestThisPhase())) {
                return;
            }
            game.setStoredValue(PHASE_STAGE_KEY, "");
        }
        PeaceNRebelsService.rollRebelDice(game);
    }
}
