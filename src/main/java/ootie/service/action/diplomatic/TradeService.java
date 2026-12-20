package ootie.service.action.diplomatic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.KeyProvince;
import ootie.game.Player;
import ootie.game.TradeNode;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.model.AreaModel;
import ootie.model.SeazoneModel;
import ootie.model.TradeCardModel;

public class TradeService {

    public record ShipMove(String sourceSeaZone, String destinationSeaZone) {}

    @ButtonHandler("tradeStart")
    public static void tradeStart(Game game, Player player, ButtonInteractionEvent event) {
        List<Button> buttons = new ArrayList<>();
        player.setDiploPower(player.getDiploPower() - 1);
        Helper.deleteButtons(event);
        List<String> tradeCards = new ArrayList<>();
        int tradeCardAmount = 3;
        if (player.getIdeas().contains("DIP-Shrewd-Trade-Practices")) {
            tradeCardAmount = 4;
        }
        for (int x = 0; x < tradeCardAmount; x++) {
            String tradeCard = game.getTradeDeck().removeFirst();
            tradeCards.add(tradeCard);
            game.getTradeDeckDiscard().add(tradeCard);
        }
    }

    public static int getTradeValue(Player player, TradeNode tradeNode) {
        return getTradeValue(player, tradeNode, true);
    }

    public static List<Player> getPlayerOrderInTradeValue(
            Game game, Player mainPlayer, TradeNode tradeNode, TradeCardModel tradeCard) {
        List<Player> players = new ArrayList<>();
        for (Player player : game.getGamePlayers()) {
            int tradeV = getTradeValue(player, tradeNode);
            if (player.isBot()
                    || tradeV < tradeCard.getTradeValueThresholds()[2]
                    || !isPlayerConnectedToTradeNode(game, player, tradeNode)) {
                continue;
            }
            int placeToPut = 0;
            for (Player player2 : players) {
                int tradeVal2 = getTradeValue(player2, tradeNode);
                if (tradeVal2 > tradeV) {
                    placeToPut++;
                } else {
                    if (tradeVal2 == tradeV && player2 == mainPlayer) {
                        placeToPut++;
                    } else {
                        break;
                    }
                }
            }
            players.add(placeToPut, player);
        }
        return players;
    }

    public static int getKeyProvinceTradeValue(Player player, TradeNode tradeNode) {
        int tradeValue = 0;
        KeyProvince prov1 = tradeNode.getKeyProvince1();
        if (prov1 != null) {
            if (player.getAllProvinces(false).contains(prov1.getName())) {
                tradeValue += prov1.getTradeValue();
            }
        }
        KeyProvince prov2 = tradeNode.getKeyProvince1();
        if (prov2 != null) {
            if (player.getAllProvinces(false).contains(prov2.getName())) {
                tradeValue += prov2.getTradeValue();
            }
        }
        KeyProvince prov3 = tradeNode.getKeyProvince1();
        if (prov3 != null) {
            if (player.getAllProvinces(false).contains(prov3.getName())) {
                tradeValue += prov3.getTradeValue();
            }
        }
        KeyProvince prov4 = tradeNode.getKeyProvince1();
        if (prov4 != null) {
            if (player.getAllProvinces(false).contains(prov4.getName())) {
                tradeValue += prov4.getTradeValue();
            }
        }
        return tradeValue;
    }

    public static boolean isPlayerConnectedToTradeNode(Game game, Player player, TradeNode tradenode) {
        return isPlayerConnectedToTradeNode(
                game, player, tradenode, player.getLightShips().keySet());
    }

    public static Optional<ShipMove> getShipMoveToConnectToTradeNode(Game game, Player player, TradeNode tradenode) {
        if (isPlayerConnectedToTradeNode(game, player, tradenode)) {
            return Optional.empty();
        }

        Set<String> occupiedSeaZones = new HashSet<>(player.getLightShips().keySet());
        for (var source : player.getLightShips().entrySet()) {
            int[] ships = source.getValue();
            if (ships == null || ships.length == 0 || ships[0] < 1) {
                continue;
            }

            SeazoneModel sourceSeaZone = Mapper.getSeazones().get(source.getKey());
            if (sourceSeaZone == null) {
                continue;
            }

            for (String destinationSeaZone : sourceSeaZone.getBorders()) {
                if (!Mapper.getSeazones().containsKey(destinationSeaZone)
                        || occupiedSeaZones.contains(destinationSeaZone)) {
                    continue;
                }

                boolean isLegalMove = true; // TODO: Replace with the actual ship-movement legality check.
                if (!isLegalMove) {
                    continue;
                }

                Set<String> hypotheticalSeaZones = new HashSet<>(occupiedSeaZones);
                if (ships[0] == 1) {
                    hypotheticalSeaZones.remove(source.getKey());
                }
                hypotheticalSeaZones.add(destinationSeaZone);

                if (isPlayerConnectedToTradeNode(game, player, tradenode, hypotheticalSeaZones)) {
                    return Optional.of(new ShipMove(source.getKey(), destinationSeaZone));
                }
            }
        }

        return Optional.empty();
    }

    private static boolean isPlayerConnectedToTradeNode(
            Game game, Player player, TradeNode tradenode, Set<String> occupiedSeaZones) {
        List<String> placesPlayerIsIn = Helper.getAreasInRealm(game, player.getRealm());
        for (String prov : player.getVassalProvinces()) {
            AreaModel area = Helper.getAreaByProvince(prov);
            if (!placesPlayerIsIn.contains(area.getId())) {
                placesPlayerIsIn.add(area.getId());
            }
        }
        for (String area : player.getInfluence()) {
            if (!placesPlayerIsIn.contains(area)) {
                placesPlayerIsIn.add(area);
            }
        }
        for (String seazone : occupiedSeaZones) {
            placesPlayerIsIn.add(seazone);
        }

        AreaModel startingArea = Helper.getAreaByProvince(player.getCapital());
        List<String> searchedPlaces = new ArrayList<>();
        List<String> placesToSearch = new ArrayList<>();
        boolean foundTradeNode = false;
        placesToSearch.add(startingArea.getId());
        while (!foundTradeNode && !placesToSearch.isEmpty()) {
            String areaOrSZ = placesToSearch.removeFirst();
            searchedPlaces.add(areaOrSZ);
            AreaModel area = Mapper.getAreas().get(areaOrSZ);
            SeazoneModel seazone = Mapper.getSeazones().get(areaOrSZ);
            if (area != null) {
                if (area.getAdjacentTradeNodes().contains(tradenode.getTradeNodeName())) {
                    foundTradeNode = true;
                    break;
                }
                for (String border : area.getBorders()) {
                    if (placesPlayerIsIn.contains(border) && !searchedPlaces.contains(border)) {
                        placesToSearch.add(border);
                    }
                }
            }
            if (seazone != null) {
                if (seazone.getAdjacentTradeNodes().contains(tradenode.getTradeNodeName())) {
                    foundTradeNode = true;
                    break;
                }
                for (String border : seazone.getBorders()) {
                    if (placesPlayerIsIn.contains(border) && !searchedPlaces.contains(border)) {
                        placesToSearch.add(border);
                    }
                }
            }
        }

        return foundTradeNode;
    }

    public static int getTradeValue(Player player, TradeNode tradeNode, boolean includeKeyProvinces) {
        int tradeValue = 0;
        if (player.getMerchants().containsKey(tradeNode.getTradeNodeName())) {
            tradeValue++;
        }
        if (includeKeyProvinces) {
            tradeValue += getKeyProvinceTradeValue(player, tradeNode);
        }
        for (String seazoneName : player.getLightShips().keySet()) {
            SeazoneModel sZ = Mapper.getSeazones().get(seazoneName);
            if (sZ != null && sZ.getAdjacentTradeNodes().contains(tradeNode.getTradeNodeName())) {
                tradeValue += player.getLightShips().get(seazoneName)[1];
            }
        }

        return tradeValue;
    }
}
