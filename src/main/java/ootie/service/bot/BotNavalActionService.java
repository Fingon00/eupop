package ootie.service.bot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.SeazoneModel;
import ootie.service.action.administrative.ColonizeService;

@UtilityClass
public class BotNavalActionService {
    public static boolean navalAction(Player bot, Game game) {
        boolean resolved = false;

        List<String> seazones = getHostileSeaZonesNextToBotPortsOrShips(bot);
        boolean placedShip = false;
        if (!seazones.isEmpty()) {
            String seazoneID = seazones.getFirst();
            int[] ships = {1, 0};
            bot.getLightShips().put(seazoneID, ships);
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), bot.getRepresentation() + " placed a light ship in " + seazoneID);
            // TODO Naval battle
            resolved = true;
        } else {
            seazones = getSeaZonesNextToBotPorts(bot);
            if (!seazones.isEmpty()) {
                placeShipNode(bot, game, seazones.getFirst());
            } else {
                if (bot.getLightShips().size() > 4) {
                    return pirateNode(bot, game, placedShip);
                } else {
                    seazones = getSeaZonesNextToBotShips(bot);
                    if (!seazones.isEmpty()) {
                        return placeShipNode(bot, game, seazones.getFirst());
                    } else {
                        return tradeCardNode(bot, game, placedShip);
                    }
                }
            }
        }
        return resolved;
    }

    public static boolean placeShipNode(Player bot, Game game, String seazoneID) {
        int[] ships = {1, 0};
        bot.getLightShips().put(seazoneID, ships);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(), bot.getRepresentation() + " placed a light ship in " + seazoneID);
        return pirateNode(bot, game, true);
    }

    public static boolean pirateNode(Player bot, Game game, boolean placedShip) {
        List<String> seazones = getSeaZonesWithPiratesNextToBotShips(bot);
        if (!seazones.isEmpty()) {
            String seazone = seazones.removeFirst();
            game.getPirates().remove(seazone);
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(), bot.getRepresentation() + " removed a pirate from " + seazone + ".");
            return true;
        } else {
            return tradeCardNode(bot, game, placedShip);
        }
    }

    public static List<String> getHostileSeaZonesNextToBotPortsOrShips(Player bot) {
        List<String> seazones = new ArrayList<>();
        List<String> portzones = getSeaZonesNextToBotPorts(bot);
        portzones.addAll(getSeaZonesNextToBotShips(bot));
        for (String portzone : portzones) {
            if (bot.getGame().getPirates().contains(portzone)) {
                seazones.add(portzone);
            } else {
                for (Player p2 : bot.getGame().getGamePlayers()) {
                    if (!bot.getAtWarWith().contains(p2.getRealm())) {
                        continue;
                    }
                    if (p2.getLightShips().keySet().contains(portzone)) {
                        seazones.add(portzone);
                    }
                    if (portzone.equalsIgnoreCase(p2.getFleet().getLocation())) {
                        seazones.add(portzone);
                    }
                }
            }
        }
        return seazones;
    }

    public static List<String> getSeaZonesNextToBotPorts(Player bot) {
        List<String> seazones = new ArrayList<>();
        for (String prov : bot.getAllProvinces(false)) {
            for (SeazoneModel sz : Mapper.getSeazones().values()) {
                if (seazones.contains(sz.getAlias())
                        || bot.getLightShips().keySet().contains(sz.getAlias())) {
                    continue;
                }
                if (sz.getAdjacentPorts().contains(prov)) {
                    seazones.add(sz.getAlias());
                }
            }
        }
        Collections.sort(seazones);
        return seazones;
    }

    public static List<String> getSeaZonesNextToBotShips(Player bot) {
        List<String> seazones = new ArrayList<>();
        for (String seazone : bot.getLightShips().keySet()) {
            for (SeazoneModel sz : Mapper.getSeazones().values()) {
                if (seazones.contains(sz.getAlias())
                        || bot.getLightShips().keySet().contains(sz.getAlias())) {
                    continue;
                }
                if (sz.getBorders().contains(seazone)) {
                    seazones.add(sz.getAlias());
                }
            }
        }
        Collections.sort(seazones);
        return seazones;
    }

    public static List<String> getSeaZonesWithPiratesNextToBotShips(Player bot) {
        List<String> seazones = getSeaZonesNextToBotShips(bot);
        List<String> seazonesWithPs = new ArrayList<>();
        for (String seazone : seazones) {
            if (bot.getGame().getPirates().contains(seazone)) {
                seazonesWithPs.add(seazone);
            }
        }
        Collections.sort(seazones);
        return seazones;
    }

    public static String getPrefferedSeaZone(List<String> seazones) {
        List<String> noTradeNode = new ArrayList<>();
        List<String> oneTradeNode = new ArrayList<>();
        List<String> twoTradeNode = new ArrayList<>();
        for (String sz : seazones) {
            SeazoneModel szM = Mapper.getSeazones().get(sz);
            if (szM.getAdjacentTradeNodes().size() == 0) {
                noTradeNode.add(sz);
            }
            if (szM.getAdjacentTradeNodes().size() == 1) {
                oneTradeNode.add(sz);
            }
            if (szM.getAdjacentTradeNodes().size() == 2) {
                twoTradeNode.add(sz);
            }
        }
        Collections.sort(twoTradeNode);
        if (!twoTradeNode.isEmpty()) {
            return twoTradeNode.getFirst();
        }
        Collections.sort(oneTradeNode);
        if (!oneTradeNode.isEmpty()) {
            return oneTradeNode.getFirst();
        }
        return noTradeNode.getFirst();
    }

    public static boolean tradeCardNode(Player bot, Game game, boolean placedShip) {

        // TODO: Draw a trade card and resolve
        // TODO: Moved merchants of bots that gained botpower to topmost valid node on the card
        if (!placedShip) {
            if (ColonizeService.getColonialClaims(bot, game).size() < 3 && nextToExplorableSeaZone(bot)) {
                return BotExploreActionService.exploreAction(bot, game);
            }
        }
        return true;
    }

    public static boolean nextToExplorableSeaZone(Player bot) {
        List<String> seazones = getSeaZonesNextToBotShips(bot);
        seazones.addAll(bot.getLightShips().keySet());
        for (String sz : seazones) {
            for (String territory : bot.getGame().getUnoccupiedTerritories()) {
                if (bot.getClaims().contains(territory)) {
                    continue;
                }
                if (Mapper.getSeazones().get(sz).getAdjacentPorts().contains(territory)) {
                    return true;
                }
            }
        }
        return false;
    }
}
