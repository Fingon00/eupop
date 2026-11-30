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

@UtilityClass
public class BotNavalActionService {
    public static boolean navalAction(Player bot, Game game) {
        boolean resolved = false;

        boolean adjacentHostileSeazones = false; // TODO: Check this
        boolean placedShip = false;
        if (adjacentHostileSeazones) {
            // TODO: Place ship in such a sea zone
            // TODO Naval battle
            resolved = true;
        } else {
            boolean adjacentEmptySeazones = false;
            if (adjacentEmptySeazones) {
                placeShipNode(bot, game, ""); // TODO: Find the sea zone
            } else {
                if (bot.getLightShips().size() > 4) {
                    return pirateNode(bot, game, placedShip);
                } else {
                    boolean adjacentSZWOShips = false;
                    if (adjacentSZWOShips) {
                        return placeShipNode(bot, game, ""); // TODO: Find the sea zone;
                    } else {
                        return tradeCardNode(bot, game, placedShip);
                    }
                }
            }
        }
        return resolved;
    }

    public static boolean placeShipNode(Player bot, Game game, String seazoneID) {
        int[] ships = {1,0};
        bot.getLightShips().put(seazoneID, ships);
        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), bot.getRepresentation()+" placed a light ship in "+seazoneID);
        return pirateNode(bot, game, true);
    }

    public static boolean pirateNode(Player bot, Game game, boolean placedShip) {
        boolean hasShipAdjacentToPirate = false;
        if (hasShipAdjacentToPirate) {
            // TODO: remove pirate
            return true;
        } else {
            return tradeCardNode(bot, game, placedShip);
        }
    }


    public static String getPrefferedSeaZone(List<String> seazones){
        List<String> noTradeNode = new ArrayList<>();
        List<String> oneTradeNode = new ArrayList<>();
        List<String> twoTradeNode = new ArrayList<>();
        for(String sz : seazones){
            SeazoneModel szM = Mapper.getSeazones().get(sz);
            if(szM.getAdjacentTradeNodes().size() == 0){
                noTradeNode.add(sz);
            }
            if(szM.getAdjacentTradeNodes().size() == 1){
                oneTradeNode.add(sz);
            }
            if(szM.getAdjacentTradeNodes().size() == 2){
                twoTradeNode.add(sz);
            }
        }
        Collections.sort(twoTradeNode);
        if(!twoTradeNode.isEmpty()){
            return twoTradeNode.getFirst();
        }
        Collections.sort(oneTradeNode);
        if(!oneTradeNode.isEmpty()){
            return oneTradeNode.getFirst();
        }
        return noTradeNode.getFirst();
    }

    public static boolean tradeCardNode(Player bot, Game game, boolean placedShip) {

        // TODO: Draw a trade card and resolve
        // TODO: Moved merchants of bots that gained botpower to topmost valid node on the card
        if (!placedShip) {
            // TODO: check if under 3 colonial claims and a ship in or adjacent to sea zone, return explore if so
            return true;
        }
        return true;
    }
}
