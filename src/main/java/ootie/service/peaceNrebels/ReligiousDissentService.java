package ootie.service.peaceNrebels;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
import org.apache.commons.lang3.StringUtils;

public class ReligiousDissentService {

    private static final String RELIGIOUS_DISSENT_STAGE_KEY = "religiousDissentStage";
    private static final String RELIGIOUS_DISSENT_STAGE = "resolving";

    public static void religiousDissent(Game game) {
        if (RELIGIOUS_DISSENT_STAGE.equals(game.getStoredValue(RELIGIOUS_DISSENT_STAGE_KEY))) {
            return;
        }
        game.setStoredValue(RELIGIOUS_DISSENT_STAGE_KEY, RELIGIOUS_DISSENT_STAGE);

        for (Player player : game.getGamePlayers()) {
            player.getReligiousDissentAreasToResolve().clear();
            player.setResolvedReligiousDissentThisPhase(false);
            player.setResolvedVassalReligiousDissentThisPhase(false);

            List<String> dissentAreas = getOwnedDissentAreas(game, player);
            List<String> vassalDissentAreas = getVassalDissentAreas(game, player);
            if (player.isBot()) {
                addBotReligiousDissentUnrest(game, player, dissentAreas);
                player.setResolvedVassalReligiousDissentThisPhase(true);
                player.setResolvedReligiousDissentThisPhase(true);
                continue;
            }

            player.getReligiousDissentAreasToResolve().addAll(dissentAreas);
            player.setResolvedVassalReligiousDissentThisPhase(vassalDissentAreas.isEmpty());
            if (dissentAreas.isEmpty() && vassalDissentAreas.isEmpty()) {
                player.setResolvedReligiousDissentThisPhase(true);
                continue;
            }

            for (String area : dissentAreas) {
                promptForOwnedAreaUnrest(player, area);
            }
            if (!vassalDissentAreas.isEmpty()) {
                promptForVassalReligiousDissent(player, vassalDissentAreas);
            }
        }

        finishReligiousDissentIfReady(game);
    }

    private static void promptForOwnedAreaUnrest(Player player, String area) {
        List<Button> buttons = new ArrayList<>();
        for (String province : getOwnedProvincesInArea(player, area)) {
            buttons.add(Buttons.red(
                    player.getRealmCheckerPrefix() + "religiousDissentOwn~" + area + "~" + province,
                    StringUtils.capitalize(province)));
        }
        if (buttons.isEmpty()) {
            throw new IllegalStateException("No owned provinces available in dissent area " + area + ".");
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation() + " must add unrest to one province in " + StringUtils.capitalize(area)
                        + " due to religious dissent.",
                buttons);
    }

    private static void promptForVassalReligiousDissent(Player player, List<String> areas) {
        List<Button> buttons = new ArrayList<>();
        for (String area : areas) {
            if (player.getInfluence().stream().anyMatch(influence -> influence.equalsIgnoreCase(area))) {
                buttons.add(Buttons.blue(
                        player.getRealmCheckerPrefix() + "religiousDissentVassalInfluence~" + area,
                        "Remove influence in " + StringUtils.capitalize(area)));
            }
        }
        for (String province : player.getVassalProvinces()) {
            AreaModel area = getAreaForProvince(province);
            if (areas.stream().anyMatch(areaID -> areaID.equalsIgnoreCase(area.getId()))) {
                buttons.add(Buttons.red(
                        player.getRealmCheckerPrefix() + "religiousDissentVassalUnrest~" + province,
                        "Add unrest to " + StringUtils.capitalize(province)));
            }
        }
        if (buttons.isEmpty()) {
            throw new IllegalStateException(
                    "No valid influence or vassal-province choices for " + player.getRealm() + ".");
        }
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(),
                player.getRepresentation()
                        + " must resolve religious dissent in one area containing a vassal province: remove influence "
                        + "there or add unrest to one of your vassal provinces.",
                buttons);
    }

    @ButtonHandler("religiousDissentOwn~")
    public static void addReligiousDissentUnrest(
            Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String[] choice = buttonID.substring("religiousDissentOwn~".length()).split("~", 2);
        if (choice.length != 2) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That religious dissent choice is invalid.");
            return;
        }

        String area = choice[0];
        String province = choice[1];
        String error = null;
        synchronized (game) {
            if (!isReligiousDissentActive(game, player)
                    || !player.getReligiousDissentAreasToResolve().contains(area)) {
                error = "That religious dissent area has already been resolved.";
            } else if (!getOwnedProvincesInArea(player, area).contains(province)) {
                error = "That province is not one of your provinces in the selected area.";
            } else {
                player.getUnrestProvinces().add(province);
                player.getReligiousDissentAreasToResolve().remove(area);
                updateReligiousDissentResolvedStatus(player);
            }
        }
        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                player.getRepresentation() + " added unrest to " + StringUtils.capitalize(province)
                        + " due to religious dissent.");
        finishReligiousDissentIfReady(game);
    }

    @ButtonHandler("religiousDissentVassalInfluence~")
    public static void removeVassalAreaInfluence(
            Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String area = buttonID.substring("religiousDissentVassalInfluence~".length());
        String error = null;
        synchronized (game) {
            if (!isReligiousDissentActive(game, player) || player.isResolvedVassalReligiousDissentThisPhase()) {
                error = "Your vassal religious dissent has already been resolved.";
            } else if (!getVassalDissentAreas(game, player).contains(area)) {
                error = "That area no longer has religious dissent in one of your vassal provinces.";
            } else {
                int influenceIndex = indexOfIgnoreCase(player.getInfluence(), area);
                if (influenceIndex < 0) {
                    error = "You have no influence in that area to remove.";
                } else {
                    player.getInfluence().remove(influenceIndex);
                    player.setResolvedVassalReligiousDissentThisPhase(true);
                    updateReligiousDissentResolvedStatus(player);
                }
            }
        }
        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                player.getRepresentation() + " removed influence from " + StringUtils.capitalize(area)
                        + " to resolve vassal religious dissent.");
        finishReligiousDissentIfReady(game);
    }

    @ButtonHandler("religiousDissentVassalUnrest~")
    public static void addVassalReligiousDissentUnrest(
            Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String province = buttonID.substring("religiousDissentVassalUnrest~".length());
        String error = null;
        synchronized (game) {
            if (!isReligiousDissentActive(game, player) || player.isResolvedVassalReligiousDissentThisPhase()) {
                error = "Your vassal religious dissent has already been resolved.";
            } else if (!player.getVassalProvinces().contains(province)
                    || !getVassalDissentAreas(game, player)
                            .contains(getAreaForProvince(province).getId())) {
                error = "That is not an eligible vassal province for religious dissent.";
            } else {
                player.getUnrestProvinces().add(province);
                player.setResolvedVassalReligiousDissentThisPhase(true);
                updateReligiousDissentResolvedStatus(player);
            }
        }
        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                player.getRepresentation() + " added unrest to vassal province " + StringUtils.capitalize(province)
                        + " to resolve religious dissent.");
        finishReligiousDissentIfReady(game);
    }

    private static List<String> getOwnedDissentAreas(Game game, Player player) {
        Set<String> areas = new LinkedHashSet<>();
        for (String province : player.getAllProvinces(true)) {
            AreaModel area = getAreaForProvince(province);
            if (hasReligiousDissent(game, player, area.getId())) {
                areas.add(area.getId());
            }
        }
        return new ArrayList<>(areas);
    }

    private static List<String> getVassalDissentAreas(Game game, Player player) {
        Set<String> areas = new LinkedHashSet<>();
        for (String province : player.getVassalProvinces()) {
            AreaModel area = getAreaForProvince(province);
            if (hasReligiousDissent(game, player, area.getId())) {
                areas.add(area.getId());
            }
        }
        return new ArrayList<>(areas);
    }

    private static boolean hasReligiousDissent(Game game, Player player, String areaID) {
        AreaModel area = Mapper.getAreas().get(areaID);
        if (area == null) {
            throw new IllegalStateException("Could not find area " + areaID + " while resolving religious dissent.");
        }
        String areaReligion = game.getConvertedAreas().getOrDefault(areaID, area.getStartingReligion1444());
        String stateReligion = normalizeReligion(player.getStateReligion());
        return !normalizeReligion(areaReligion).equalsIgnoreCase(stateReligion);
    }

    private static String normalizeReligion(String religion) {
        if (religion == null) {
            throw new IllegalStateException("Religion is missing while resolving religious dissent.");
        }
        return "Counter-Reformed".equalsIgnoreCase(religion) ? "Catholic" : religion;
    }

    private static AreaModel getAreaForProvince(String province) {
        AreaModel area = Helper.getAreaByProvince(province);
        if (area == null) {
            throw new IllegalStateException("Could not find an area for province " + province + ".");
        }
        return area;
    }

    private static List<String> getOwnedProvincesInArea(Player player, String areaID) {
        List<String> provinces = new ArrayList<>();
        for (String province : player.getAllProvinces(true)) {
            if (getAreaForProvince(province).getId().equalsIgnoreCase(areaID)) {
                provinces.add(province);
            }
        }
        return provinces;
    }

    private static void addBotReligiousDissentUnrest(Game game, Player bot, List<String> dissentAreas) {
        if (dissentAreas.isEmpty()) {
            return;
        }
        Set<String> dissentAreaSet = new LinkedHashSet<>(dissentAreas);
        List<String> provinces = new ArrayList<>();
        provinces.addAll(bot.getSmallProvinces());
        provinces.addAll(bot.getLargeProvinces());
        provinces.removeIf(province -> game.isProvinceOccupied(province)
                || dissentAreaSet.stream()
                        .noneMatch(area -> area.equalsIgnoreCase(
                                getAreaForProvince(province).getId())));
        provinces.sort(Comparator.comparing(
                        (String province) -> !bot.getSmallProvinces().contains(province))
                .thenComparing(String.CASE_INSENSITIVE_ORDER));
        if (!provinces.isEmpty()) {
            String province = provinces.getFirst();
            bot.getUnrestProvinces().add(province);
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " added unrest to " + StringUtils.capitalize(province)
                            + " due to religious dissent.");
        }
    }

    private static boolean isReligiousDissentActive(Game game, Player player) {
        return RELIGIOUS_DISSENT_STAGE.equals(game.getStoredValue(RELIGIOUS_DISSENT_STAGE_KEY))
                && !player.isBot()
                && !player.isResolvedReligiousDissentThisPhase();
    }

    private static void updateReligiousDissentResolvedStatus(Player player) {
        player.setResolvedReligiousDissentThisPhase(
                player.getReligiousDissentAreasToResolve().isEmpty()
                        && player.isResolvedVassalReligiousDissentThisPhase());
    }

    private static int indexOfIgnoreCase(List<String> values, String value) {
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i).equalsIgnoreCase(value)) {
                return i;
            }
        }
        return -1;
    }

    private static void finishReligiousDissentIfReady(Game game) {
        synchronized (game) {
            if (!RELIGIOUS_DISSENT_STAGE.equals(game.getStoredValue(RELIGIOUS_DISSENT_STAGE_KEY))
                    || game.getGamePlayers().stream()
                            .anyMatch(player -> !player.isResolvedReligiousDissentThisPhase())) {
                return;
            }
            game.setStoredValue(RELIGIOUS_DISSENT_STAGE_KEY, "");
        }
        GainRemoveUnrestService.gainRemoveUnrest(game);
    }
}
