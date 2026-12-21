package ootie.service.bot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.ProvinceModel;
import ootie.model.RealmModel;

@UtilityClass
public class BotDiplomacyActionService {
    public static boolean diplomacyAction(Player bot, Game game) {
        for (String alliedRealm : bot.getRoyalMarriages()) {
            if (!bot.getAlliances().contains(alliedRealm)) {
                continue;
            }
            String target = findAdjacentTarget(bot, game, alliedRealm);
            if (target != null) {
                return diplomacyOnTarget(bot, game, target);
            }
        }

        String target = selectAdjacentNPR(bot, game);
        if (target != null) {
            return diplomacyOnTarget(bot, game, target);
        }

        // TODO: Resolve the separate Diplomatic Target Chart.
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                bot.getRepresentation()
                        + " could not find a confident adjacent Diplomacy target; Diplomatic Target Chart is TODO.");
        return false;
    }

    private static String findAdjacentTarget(Player bot, Game game, String realm) {
        for (String province : bot.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area == null) {
                continue;
            }
            for (String border : area.getBorders()) {
                for (String candidate : Helper.getRealmsInArea(game, border)) {
                    if (candidate.equalsIgnoreCase(realm)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static String selectAdjacentNPR(Player bot, Game game) {
        List<String> candidates = new ArrayList<>();
        for (String province : bot.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area == null) {
                continue;
            }
            for (String border : area.getBorders()) {
                for (String realm : Helper.getRealmsInArea(game, border)) {
                    if (realm.equalsIgnoreCase(bot.getRealm())
                            || game.getPlayerByRealmOrColor(realm) != null
                            || candidates.contains(realm)) {
                        continue;
                    }
                    candidates.add(realm);
                }
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        Collections.sort(candidates);
        candidates.sort((left, right) ->
                Integer.compare(Helper.getBaseTaxOfRealm(game, right), Helper.getBaseTaxOfRealm(game, left)));
        return candidates.getFirst();
    }

    private static boolean diplomacyOnTarget(Player bot, Game game, String target) {
        List<String> targetAreas = Helper.getAreasInRealm(game, target);
        if (targetAreas.isEmpty()) {
            return false;
        }

        int botInfluence = Helper.getAllInfluenceInNPRAreas(game, target, bot);
        int targetTax = Helper.getBaseTaxOfRealm(game, target);
        int opponentInfluence = getOpponentInfluence(game, target, bot);

        if (botInfluence >= targetTax + opponentInfluence) {
            annexNPR(bot, game, target, targetAreas, targetTax + opponentInfluence);
            placeCoreIfAvailable(bot, game, targetAreas);
            return true;
        }

        String freeArea = findFreeTargetArea(game, targetAreas);
        if (freeArea != null) {
            bot.getInfluence().add(freeArea);
            botInfluence++;
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " added 1 influence in " + freeArea + " during the Diplomacy action.");

            if (tryForgeAlliance(bot, game, target, targetAreas)) {
                return true;
            }

            if (!bot.getRoyalMarriages().contains(target) && bot.getDiploPower() > 0) {
                int roll = new Random().nextInt(6) + 1;
                if (roll >= 3) {
                    bot.getRoyalMarriages().add(target);
                    bot.setDiploPower(bot.getDiploPower() - 1);
                    MessageHelper.sendMessageToChannel(
                            game.getMainGameChannel(),
                            bot.getRepresentation() + " entered a Royal Marriage with " + target + " (d6 rolled " + roll
                                    + ").");
                } else {
                    addInfluenceWhereNotPlaced(bot, game, targetAreas);
                }
            }
            return true;
        }

        if (bot.getBotPower() >= 2) {
            bot.spendBotPower(2);
            for (String area : targetAreas) {
                if (game.getInfluenceInArea(area).size() < 5) {
                    bot.getInfluence().add(area);
                    break;
                }
            }
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " spent 2 Bot Power to add influence in " + target
                            + " during the Diplomacy action.");
            return true;
        }

        return false;
    }

    private static int getOpponentInfluence(Game game, String target, Player bot) {
        int opponentInfluence = 0;
        for (String area : Helper.getAreasInRealm(game, target)) {
            for (String color : game.getInfluenceInArea(area)) {
                if (!color.equalsIgnoreCase(bot.getColor())) {
                    opponentInfluence++;
                }
            }
        }
        return opponentInfluence;
    }

    private static String findFreeTargetArea(Game game, List<String> targetAreas) {
        for (String area : targetAreas) {
            if (game.getInfluenceInArea(area).size() < 5) {
                return area;
            }
        }
        return null;
    }

    private static boolean tryForgeAlliance(Player bot, Game game, String target, List<String> targetAreas) {
        if (bot.getAlliances().contains(target)) {
            return false;
        }
        if (bot.getAtWarWith().contains(target)) {
            return false;
        }
        for (String area : targetAreas) {
            if (game.getInfluenceInArea(area).stream()
                            .filter(color -> color.equalsIgnoreCase(bot.getColor()))
                            .count()
                    < 2) {
                return false;
            }
        }
        int cost = Math.max(3, (Helper.getBaseTaxOfRealm(game, target) + 1) / 2);
        if (bot.getDiploPower() < cost) {
            return false;
        }
        for (Player player : game.getGamePlayers()) {
            if (player.getAlliances().remove(target)) {
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(),
                        player.getRepresentation() + " lost their alliance with " + target + ".");
            }
        }
        bot.getAlliances().add(target);
        bot.setDiploPower(bot.getDiploPower() - cost);
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                bot.getRepresentation() + " forged an alliance with " + target + " during the Diplomacy action.");
        return true;
    }

    private static void addInfluenceWhereNotPlaced(Player bot, Game game, List<String> targetAreas) {
        for (String area : targetAreas) {
            if (game.getInfluenceInArea(area).isEmpty()) {
                if (game.getInfluenceInArea(area).size() < 5) {
                    bot.getInfluence().add(area);
                    MessageHelper.sendMessageToChannel(
                            game.getMainGameChannel(),
                            bot.getRepresentation() + " added influence in " + area
                                    + " after the Royal Marriage roll.");
                    return;
                }
            }
        }
        for (String area : bot.getInfluence()) {
            if (game.getInfluenceInArea(area).size() < 5) {
                bot.getInfluence().add(area);
                return;
            }
        }
    }

    private static void annexNPR(Player bot, Game game, String target, List<String> targetAreas, int influenceRemoved) {
        for (Player player : game.getGamePlayers()) {
            if (player.getRealm().equalsIgnoreCase(target)) {
                continue;
            }
            for (String area : targetAreas) {
                player.getInfluence().remove(area);
            }
        }

        int removed = 0;
        while (removed < influenceRemoved) {
            if (bot.getInfluence().isEmpty()) {
                break;
            }
            String area = bot.getInfluence().removeFirst();
            if (targetAreas.contains(area)) {
                removed++;
            } else {
                bot.getInfluence().add(area);
                break;
            }
        }
        RealmModel targetRealm = Mapper.getRealms().get(target);
        if (targetRealm != null) {
            for (String province : targetRealm.getProvinces1444()) {
                Player owner = game.getProvinceOwner(province);
                if (owner == null) {
                    ProvinceModel provinceModel = Mapper.getProvinces().get(province);
                    if (provinceModel != null && provinceModel.isLarge()) {
                        if (!bot.getLargeProvinces().contains(province)) {
                            bot.getLargeProvinces().add(province);
                        }
                    } else if (!bot.getSmallProvinces().contains(province)) {
                        bot.getSmallProvinces().add(province);
                    }
                }
            }
        }
        bot.scorePrestige(3, "annexing " + target + " during the Diplomacy action.");
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                bot.getRepresentation() + " annexed " + target + " during the Diplomacy action.");
    }

    private static void placeCoreIfAvailable(Player bot, Game game, List<String> targetAreas) {
        if (bot.getCoredAreas().size() >= 2 || bot.getBotPower() < 1) {
            return;
        }
        for (String area : targetAreas) {
            if (Helper.doesPlayerOwnAllProvincesInArea(bot, area)
                    && !bot.getCoredAreas().contains(area)) {
                bot.spendBotPower(1);
                bot.getCoredAreas().add(area);
                for (Player player : game.getGamePlayers()) {
                    player.getClaims().remove(area);
                }
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(),
                        bot.getRepresentation() + " placed a Core in " + area + " during the Diplomacy action.");
                return;
            }
        }
    }
}
