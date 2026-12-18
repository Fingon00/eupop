package ootie.service.action.diplomatic;

import java.util.ArrayList;
import java.util.List;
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
        List<String> areas = Helper.getAreasInRealm(game, player.getRealm());
        for (String prov : player.getVassalProvinces()) {
            AreaModel area = Helper.getAreaByProvince(prov);
            if (!areas.contains(area.getId())) {
                areas.add(area.getId());
            }
        }
        for (String area : player.getInfluence()) {
            if (!areas.contains(area)) {
                areas.add(area);
            }
        }
        for (String seazone : player.getLightShips().keySet()) {
            areas.add(seazone);
        }
        for (SeazoneModel seazone : Mapper.getSeazones().values()) {
            if (seazone.getAdjacentTradeNodes().contains(tradenode.getTradeNodeName())) {}
        }

        return true;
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
