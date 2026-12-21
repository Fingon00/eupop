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
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;

public class ExcommunicationService {
    public static final int REQUIRED_INFLUENCE_DISCARD = 4;

    public static void excommunicate(Game game, Player player) {
        excommunicate(game, null, player);
    }

    public static void excommunicate(Game game, Player source, Player player) {
        if (player.isExcommunicated()) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), player.getRepresentation() + " is already excommunicated.");
            return;
        }

        player.setExcommunicated(true);
        player.setPrestige(player.getPrestige() - 1);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                (source == null
                                ? player.getRepresentation()
                                : source.getRepresentation() + " excommunicated " + player.getRepresentation())
                        + ". They lose 1 prestige ("
                        + (player.getPrestige() + 1)
                        + " -> "
                        + player.getPrestige()
                        + ").");

        boolean removedCardinal = false;
        for (int index = 0; index < game.getNonRomaCardinals().size(); index++) {
            if (game.getNonRomaCardinals().get(index).equalsIgnoreCase(player.getRealm())) {
                game.getNonRomaCardinals().remove(index);
                removedCardinal = true;
                break;
            }
        }
        if (removedCardinal) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), player.getRepresentation() + " lost their first non-Roma cardinal.");
        }

        discardCatholicInfluence(game, player);
    }

    @ButtonHandler("excommunicateStart")
    public static void excommunicateStart(Game game, Player player, ButtonInteractionEvent event) {
        if (game.getPapalController() != player
                || game.getCrusadeTokenArea() != null
                || hasExcommunicatedPlayer(game)) {
            Helper.deleteTheOneButton(event);
            return;
        }

        Helper.deleteButtons(event);
        List<Button> buttons = new ArrayList<>();
        for (Player target : game.getGamePlayers()) {
            if (target != player
                    && !target.isExcommunicated()
                    && isCatholicRealm(target)
                    && target.getRealm() != null) {
                buttons.add(
                        Buttons.red("excommunicateTarget_" + target.getRealm(), "Excommunicate " + target.getRealm()));
            }
        }
        if (buttons.isEmpty()) {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " has no eligible player to excommunicate.");
            return;
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(), player.getRepresentation() + " choose a realm to excommunicate.", buttons);
    }

    @ButtonHandler("excommunicateTarget_")
    public static void excommunicateTarget(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        Helper.deleteButtons(event);
        String realm = buttonID.substring("excommunicateTarget_".length());
        Player target = game.getPlayerByRealmOrColor(realm);
        if (target == null) {
            return;
        }
        excommunicate(game, player, target);
    }

    @ButtonHandler("excommunicationRemoveInfluence_")
    public static void removeInfluence(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String suffix = buttonID.substring("excommunicationRemoveInfluence_".length());
        int separator = suffix.lastIndexOf('_');
        if (separator < 0) {
            return;
        }

        String area;
        int remaining;
        try {
            area = suffix.substring(0, separator);
            remaining = Integer.parseInt(suffix.substring(separator + 1));
        } catch (RuntimeException e) {
            return;
        }

        if (player.getInfluence().remove(area)) {
            remaining--;
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    player.getRepresentation() + " discarded influence from " + area + " due to excommunication.");
        }

        Helper.deleteTheOneButton(event);
        if (remaining > 0) {
            promptCatholicInfluenceDiscard(game, player, remaining);
        } else {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    player.getRepresentation() + " discarded all 4 required influence " + "from Catholic Areas.");
        }
    }

    public static List<String> getCatholicInfluenceAreas(Game game, Player player) {
        List<String> areas = new ArrayList<>();
        for (String area : player.getInfluence()) {
            if (!areas.contains(area) && isCatholicArea(game, area)) {
                areas.add(area);
            }
        }
        return areas;
    }

    public static List<Player> getEligibleTargets(Game game, Player source) {
        List<Player> targets = new ArrayList<>();
        if (source == null || source.isExcommunicated() || hasExcommunicatedPlayer(game)) {
            return targets;
        }
        for (Player target : game.getGamePlayers()) {
            if (target != source
                    && !target.isExcommunicated()
                    && isCatholicRealm(target)
                    && target.getRealm() != null) {
                targets.add(target);
            }
        }
        return targets;
    }

    public static void discardCatholicInfluence(Game game, Player player) {
        List<String> catholicAreas = getCatholicInfluenceAreas(game, player);
        int catholicInfluence = 0;
        for (String area : catholicAreas) {
            catholicInfluence += (int) player.getInfluence().stream()
                    .filter(area::equalsIgnoreCase)
                    .count();
        }

        if (catholicInfluence <= REQUIRED_INFLUENCE_DISCARD) {
            for (String area : catholicAreas) {
                while (player.getInfluence().remove(area)) {
                    // Remove each influence cube from Catholic Areas.
                }
            }
            if (catholicInfluence > 0) {
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(),
                        player.getRepresentation() + " automatically discarded "
                                + catholicInfluence
                                + " influence from Catholic Areas.");
            }
            return;
        }

        promptCatholicInfluenceDiscard(game, player, REQUIRED_INFLUENCE_DISCARD);
    }

    private static void promptCatholicInfluenceDiscard(Game game, Player player, int remaining) {
        List<Button> buttons = new ArrayList<>();
        for (String area : getCatholicInfluenceAreas(game, player)) {
            buttons.add(Buttons.red(
                    "excommunicationRemoveInfluence_" + area + "_" + remaining, "Discard influence from " + area));
        }
        if (buttons.isEmpty()) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    player.getRepresentation() + " has no remaining Catholic Area influence to discard.");
            return;
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " must discard " + remaining + " influence from Catholic Areas.",
                buttons);
    }

    public static boolean isCatholicArea(Game game, String areaID) {
        if (game.getConvertedAreas().containsKey(areaID)) {
            String religion = game.getConvertedAreas().get(areaID);
            return "Catholic".equalsIgnoreCase(religion) || "Counter-Reformed".equalsIgnoreCase(religion);
        }
        AreaModel area = Mapper.getAreas().get(areaID);
        if (area == null) {
            return false;
        }
        String religion = area.getStartingReligion1444();
        return "Catholic".equalsIgnoreCase(religion) || "Counter-Reformed".equalsIgnoreCase(religion);
    }

    private static boolean isCatholicRealm(Player player) {
        return "Catholic".equalsIgnoreCase(player.getStateReligion())
                || "Counter-Reformed".equalsIgnoreCase(player.getStateReligion());
    }

    private static boolean hasExcommunicatedPlayer(Game game) {
        for (Player player : game.getGamePlayers()) {
            if (player.isExcommunicated()) {
                return true;
            }
        }
        return false;
    }
}
