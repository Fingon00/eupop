package ootie.service.bot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.ProvinceModel;
import ootie.model.SeazoneModel;

@UtilityClass
public class BotExploreActionService {
    private static final int MAX_EXPLORABLE_SEAZONE_DISTANCE = 3;

    private record ColonialChainNode(String id, boolean seazone, boolean usesPlacement) {}

    private record ColonialChainStep(ColonialChainNode node, int distance) {}

    public static boolean exploreAction(Player bot, Game game) {
        int colonialClaims =
                BotColonizeActionService.getColonialClaims(bot, game).size();
        if (colonialClaims > 2) {
            return colonialTownNode(bot, game);
        } else {
            if (getVacantTerritoriesNextToBotTown(bot, game).size() > 0) {
                return rollDieNode(bot, game);
            } else {
                if (bot.getIdeas().contains("Quest for the New World")) {
                    if (getVacantTerritoriesNextToBotBoat(bot, game).size() > 0) {
                        return rollDieNode(bot, game);
                    } else {
                        List<SeazoneModel> explorableSeazonesBotCanPlaceIn =
                                getExplorableSeazonesBotCanPlaceIn(bot, game);
                        if (!explorableSeazonesBotCanPlaceIn.isEmpty()) {
                            String seazoneID =
                                    explorableSeazonesBotCanPlaceIn.get(0).getId();
                            int[] ships = {1, 0};
                            bot.getLightShips().put(seazoneID, ships);
                            boolean navalBattle = isNavalBattle(bot, game, seazoneID);
                            if (navalBattle) {
                                BotNavalBattleResolution.resolveNavalBattle(bot, game, seazoneID);
                                return true;
                            } else {
                                return rollDieNode(bot, game);
                            }
                        } else {
                            return placeShipNode(bot, game);
                        }
                    }
                } else {
                    bot.researchIdea("Quest for the New World");
                    MessageHelper.sendMessageToChannel(
                            bot.getActionsChannel(),
                            bot.getRepresentation() + " has gained the idea: Quest for the New World");
                    return true;
                }
            }
        }
    }

    public static List<SeazoneModel> getSeazonesBotCanPlaceIn(Player bot, Game game) {
        List<SeazoneModel> seazonesBotCanPlaceIn = new ArrayList<>();
        for (SeazoneModel seazone : Mapper.getSeazones().values()) {
            if (bot.getLightShips().containsKey(seazone.getId())) {
                continue;
            }
            for (String border : seazone.getBorders()) {
                if (bot.getAllProvinces().contains(border.toLowerCase())) {
                    seazonesBotCanPlaceIn.add(seazone);
                }
                if (bot.getLightShips().containsKey(border)) {
                    seazonesBotCanPlaceIn.add(seazone);
                }
            }
            for (String adjacentPort : seazone.getAdjacentPorts()) {
                if (bot.getAllProvinces().contains(adjacentPort.toLowerCase())) {
                    seazonesBotCanPlaceIn.add(seazone);
                }
            }
        }
        Collections.sort(seazonesBotCanPlaceIn, (s1, s2) -> s1.getId().compareTo(s2.getId()));
        return seazonesBotCanPlaceIn;
    }

    public static List<SeazoneModel> getExplorableSeazonesBotCanPlaceIn(Player bot, Game game) {
        List<SeazoneModel> explorableSeazones = new ArrayList<>();
        List<SeazoneModel> placeableSeazones = getSeazonesBotCanPlaceIn(bot, game);
        for (SeazoneModel seazone : getExplorableSeazones(game)) {
            if (placeableSeazones.contains(seazone)) {
                explorableSeazones.add(seazone);
            }
        }
        Collections.sort(explorableSeazones, (s1, s2) -> s1.getId().compareTo(s2.getId()));
        return explorableSeazones;
    }

    public static SeazoneModel getSeazoneToPlaceShipWithinThreeSpacesOfExplorable(Player bot, Game game) {
        List<SeazoneModel> placeableSeazones = getSeazonesBotCanPlaceIn(bot, game);
        Set<String> explorableSeazoneIDs = new HashSet<>();
        for (SeazoneModel seazone : getExplorableSeazones(game)) {
            explorableSeazoneIDs.add(seazone.getId());
        }

        SeazoneModel bestPlacement = null;
        int bestDistance = MAX_EXPLORABLE_SEAZONE_DISTANCE + 1;
        for (SeazoneModel placement : placeableSeazones) {
            Map<String, Integer> distances = new HashMap<>();
            ArrayDeque<String> queue = new ArrayDeque<>();
            distances.put(placement.getId(), 0);
            queue.add(placement.getId());

            while (!queue.isEmpty()) {
                String currentID = queue.remove();
                int distance = distances.get(currentID);
                if (explorableSeazoneIDs.contains(currentID)) {
                    if (bestPlacement == null
                            || distance < bestDistance
                            || (distance == bestDistance && placement.getId().compareTo(bestPlacement.getId()) < 0)) {
                        bestPlacement = placement;
                        bestDistance = distance;
                    }
                    break;
                }
                if (distance >= MAX_EXPLORABLE_SEAZONE_DISTANCE || distance >= bestDistance) {
                    continue;
                }

                SeazoneModel current = Mapper.getSeazones().get(currentID);
                for (String border : current.getBorders()) {
                    if (Mapper.getSeazones().containsKey(border) && !distances.containsKey(border)) {
                        distances.put(border, distance + 1);
                        queue.add(border);
                    }
                }
            }
        }
        return bestPlacement;
    }

    public static SeazoneModel getSeazoneToPlaceShipToConnectColonialClaimToCapital(Player bot, Game game) {
        List<String> colonialClaims = BotColonizeActionService.getColonialClaims(bot, game);
        AreaModel capitalArea = Helper.getAreaByProvince(bot.getCapital());
        if (colonialClaims.isEmpty() || capitalArea == null) {
            return null;
        }

        Set<String> botProvinces = new HashSet<>(bot.getAllProvinces());
        SeazoneModel bestPlacement = null;
        int shortestChain = Integer.MAX_VALUE;
        Set<String> checkedPlacementIDs = new HashSet<>();

        for (SeazoneModel placement : getSeazonesBotCanPlaceIn(bot, game)) {
            if (!checkedPlacementIDs.add(placement.getId())) {
                continue;
            }

            int placementChainLength = Integer.MAX_VALUE;
            for (String claim : colonialClaims) {
                placementChainLength = Math.min(
                        placementChainLength,
                        getColonialChainLength(bot, claim, capitalArea, placement.getId(), botProvinces));
            }

            if (placementChainLength < shortestChain
                    || (placementChainLength == shortestChain
                            && placementChainLength != Integer.MAX_VALUE
                            && placement.getId().compareTo(bestPlacement.getId()) < 0)) {
                bestPlacement = placement;
                shortestChain = placementChainLength;
            }
        }
        return bestPlacement;
    }

    private static int getColonialChainLength(
            Player bot, String claim, AreaModel capitalArea, String placementSeazoneID, Set<String> botProvinces) {
        AreaModel claimArea = Helper.getAreaByProvince(claim);
        boolean startsInSeazone = claimArea == null;
        String startingID = startsInSeazone ? claim : claimArea.getId();
        if (startsInSeazone && !Mapper.getSeazones().containsKey(startingID)) {
            return Integer.MAX_VALUE;
        }

        ColonialChainNode start =
                new ColonialChainNode(startingID, startsInSeazone, startingID.equals(placementSeazoneID));
        ArrayDeque<ColonialChainStep> queue = new ArrayDeque<>();
        Set<ColonialChainNode> visited = new HashSet<>();
        queue.add(new ColonialChainStep(start, 0));
        visited.add(start);

        while (!queue.isEmpty()) {
            ColonialChainStep step = queue.remove();
            ColonialChainNode current = step.node();
            List<String> borders = current.seazone()
                    ? Mapper.getSeazones().get(current.id()).getBorders()
                    : Mapper.getAreas().get(current.id()).getBorders();

            for (String border : borders) {
                if (Mapper.getSeazones().containsKey(border)) {
                    if (!bot.getLightShips().containsKey(border) && !border.equals(placementSeazoneID)) {
                        continue;
                    }
                    ColonialChainNode next = new ColonialChainNode(
                            border, true, current.usesPlacement() || border.equals(placementSeazoneID));
                    if (visited.add(next)) {
                        queue.add(new ColonialChainStep(next, step.distance() + 1));
                    }
                    continue;
                }

                AreaModel adjacentArea = Mapper.getAreas().get(border);
                if (adjacentArea == capitalArea && current.usesPlacement()) {
                    return step.distance() + 1;
                }
                if (adjacentArea != null && adjacentArea.getProvinces().stream().anyMatch(botProvinces::contains)) {
                    ColonialChainNode next = new ColonialChainNode(border, false, current.usesPlacement());
                    if (visited.add(next)) {
                        queue.add(new ColonialChainStep(next, step.distance() + 1));
                    }
                }
            }
        }
        return Integer.MAX_VALUE;
    }

    public static List<SeazoneModel> getExplorableSeazones(Game game) {
        List<SeazoneModel> explorableSeazones = new ArrayList<>();
        for (String territory : game.getUnoccupiedTerritories()) {
            AreaModel area = Helper.getAreaByProvince(territory);
            for (String border : area.getBorders()) {
                if (Mapper.getSeazones().containsKey(border)) {
                    explorableSeazones.add(Mapper.getSeazones().get(border));
                }
            }
        }
        return explorableSeazones;
    }

    public static List<String> getVacantTerritoriesNextToBotTown(Player bot, Game game) {
        List<String> territories = new ArrayList<>();
        for (String territory : game.getUnoccupiedTerritories()) {
            ProvinceModel province = Helper.getProvinceModel(territory);
            if (province.getTerritoryNumber() != 1) {
                continue;
            }
            AreaModel area = Helper.getAreaByProvince(territory);
            for (String border : area.getBorders()) {
                if (bot.getAllProvinces().contains(border.toLowerCase())) {
                    territories.add(territory);
                }
            }
        }
        return territories;
    }

    public static List<String> getVacantTerritoriesNextToBotBoat(Player bot, Game game) {
        List<String> territories = new ArrayList<>();
        for (String territory : game.getUnoccupiedTerritories()) {
            ProvinceModel province = Helper.getProvinceModel(territory);
            if (province.getTerritoryNumber() != 1) {
                continue;
            }
            AreaModel area = Helper.getAreaByProvince(territory);
            for (String border : area.getBorders()) {
                if (bot.getLightShips().containsKey(border)) {
                    territories.add(territory);
                }
            }
        }
        return territories;
    }

    public static boolean rollDieNode(Player bot, Game game) {
        int result = new Random().nextInt(6) + 1;
        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), "The die rolled a " + result);
        if (result < 5) {
            return eligibleTerNode(bot, game, result);
        } else {
            if (bot.getBotPower() > 1) {
                bot.spendBotPower(1);
                return eligibleTerNode(bot, game, result);
            } else {
                // Remove ship from distant continent
                return true;
            }
        }
    }

    public static boolean isNavalBattle(Player bot, Game game, String seazoneID) {
        boolean navalBattle = false;
        if (game.getPirates().contains(seazoneID)) {
            navalBattle = true;
        } else {
            for (Player p2 : game.getGamePlayers()) {
                if (!bot.getAtWarWith().contains(p2.getRealm())) {
                    continue;
                }
                if (p2.getLightShips().keySet().contains(seazoneID)) {
                    navalBattle = true;
                }
                if (seazoneID.equalsIgnoreCase(p2.getFleet().getLocation())) {
                    navalBattle = true;
                }
            }
        }
        return navalBattle;
    }

    public static boolean placeShipNode(Player bot, Game game) {
        SeazoneModel seazoneToPlaceShip = getSeazoneToPlaceShipWithinThreeSpacesOfExplorable(bot, game);
        if (seazoneToPlaceShip != null) {
            String seazoneID = seazoneToPlaceShip.getId();
            int[] ships = {1, 0};
            bot.getLightShips().put(seazoneID, ships);
            boolean navalBattle = isNavalBattle(bot, game, seazoneID);
            if (navalBattle) {
                BotNavalBattleResolution.resolveNavalBattle(bot, game, seazoneID);
            }
            return true;
        } else {
            return colonialTownNode(bot, game);
        }
    }

    public static boolean eligibleTerNode(Player bot, Game game, int result) {
        boolean matchedEligibleTer = false;
        if (matchedEligibleTer) {
            // place claim on eligible ter
            bot.scorePrestige(2, "placed a claim on an eligible territory");
            boolean firstClaim = false;
            if (firstClaim) {
                // add trade cards matching continent
            }
            return true;
        } else {
            boolean elgProvToDisc = false;
            if (elgProvToDisc) {
                // place claim on dist prov
                boolean firstClaim = false;
                if (firstClaim) {
                    // add trade cards matching continent
                }
                return true;
            } else {
                return placeShipNode(bot, game);
            }
        }
    }

    public static boolean colonialTownNode(Player bot, Game game) {
        if (BotColonizeActionService.getColonialClaimsConnectedToBotCapital(bot, game)
                        .size()
                > 0) {
            if (bot.getColonists() > 2) {
                return BotColonizeActionService.colonizeAction(bot, game);
            } else {
                bot.setColonists(bot.getColonists() + 1);
                bot.setBotPower(bot.getBotPower() + 1);
                MessageHelper.sendMessageToChannel(
                        bot.getActionsChannel(), bot.getRepresentation() + " gained 1 bot power and 1 colonist.");
                return true;
            }
        } else {
            SeazoneModel seazoneToPlaceShip = getSeazoneToPlaceShipToConnectColonialClaimToCapital(bot, game);
            if (seazoneToPlaceShip != null) {
                String seazoneID = seazoneToPlaceShip.getId();
                int[] ships = {1, 0};
                bot.getLightShips().put(seazoneID, ships);
                boolean navalBattle = isNavalBattle(bot, game, seazoneID);
                if (navalBattle) {
                    BotNavalBattleResolution.resolveNavalBattle(bot, game, seazoneID);
                }
                return true;
            } else {
                bot.scorePrestige(
                        2 + bot.getColonists(),
                        "not being able to place a ship that would bring the bot closer to establishing a connection.");
                bot.setColonists(0);
                List<String> colonialClaims = BotColonizeActionService.getColonialClaims(bot, game);
                for (String claim : colonialClaims) {
                    bot.getClaims().remove(claim);
                }
            }
            return true;
        }
    }
}
