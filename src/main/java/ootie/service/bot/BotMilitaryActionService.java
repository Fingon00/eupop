package ootie.service.bot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.experimental.UtilityClass;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;

@UtilityClass
public class BotMilitaryActionService {
    public static boolean militaryAction(Player bot, Game game) {
        if (bot.getAtWarWith().isEmpty()) {
            return militaryClaimNode(bot, game);
        }
        return militaryAtWarNode(bot, game);
    }

    private static boolean militaryClaimNode(Player bot, Game game) {
        if (!bot.getClaims().isEmpty()) {
            String claim = bot.getClaims().getFirst();
            if (Mapper.getAreas().containsKey(claim)) {
                String realm = selectRealmForClaim(bot, game, claim);
                if (realm != null) {
                    // TODO: Resolve the Military Target Chart for realm claims.
                    // The chart result is intentionally not guessed here.
                    MessageHelper.sendMessageToChannel(
                            game.getMainGameChannel(),
                            bot.getRepresentation() + " has a claim in " + claim
                                    + ", but Military Target Chart resolution is TODO.");
                    return true;
                }
            }
        }

        // TODO: Resolve adjacent Battleground/Disputed Strength (DS) nodes.
        // TODO: Resolve and implement the separate Military Target Chart.
        MessageHelper.sendMessageToChannel(
                game.getMainGameChannel(),
                bot.getRepresentation() + " could not resolve its Military action; Military Target Chart is TODO.");
        return false;
    }

    private static String selectRealmForClaim(Player bot, Game game, String claim) {
        List<String> realms = Helper.getRealmsInArea(game, claim);
        if (realms.isEmpty()) {
            return null;
        }
        List<Player> opponents = new ArrayList<>();
        for (String realm : realms) {
            Player opponent = game.getPlayerByRealmOrColor(realm);
            if (opponent != null && opponent != bot) {
                opponents.add(opponent);
            }
        }
        if (!opponents.isEmpty()) {
            return bot.selectOpponentForBotAction(opponents).getRealm();
        }
        return realms.stream()
                .max((left, right) ->
                        Integer.compare(Helper.getBaseTaxOfRealm(game, left), Helper.getBaseTaxOfRealm(game, right)))
                .orElse(null);
    }

    private static boolean militaryAtWarNode(Player bot, Game game) {
        List<Player> enemies = new ArrayList<>();
        for (String realm : bot.getAtWarWith()) {
            Player enemy = game.getPlayerByRealmOrColor(realm);
            if (enemy != null) {
                enemies.add(enemy);
            }
        }
        if (enemies.isEmpty()) {
            return false;
        }

        Player enemy = enemies.size() == 1 ? enemies.getFirst() : bot.selectOpponentForBotAction(enemies);
        ensureBotArmyInOwnOrEnemyArea(bot, game, enemy);

        int armySize = getArmySize(bot);
        int enemySize = getRealmArmyStrength(enemy);
        if (armySize < 3) {
            if (bot.getBotPower() >= 2) {
                int recruits = 3 - armySize;
                bot.getArmy1().setInfantry(bot.getArmy1().getInfantry() + recruits);
                MessageHelper.sendMessageToChannel(
                        game.getMainGameChannel(),
                        bot.getRepresentation() + " recruited " + recruits + " infantry for the Military action.");
                armySize = getArmySize(bot);
            }
        }

        if (armySize >= enemySize * 2 && bot.getArmy1().getLocation() != null) {
            bot.getArmy1().setLocation(getPreferredAreaNearEnemy(bot, enemy));
        }

        // TODO: Route movement placements into land/naval battle resolution.
        // BotNavalBattleResolution and the land battle chart are not implemented.
        if (bot.getArmy1().getLocation() != null) {
            MessageHelper.sendMessageToChannel(
                    game.getMainGameChannel(),
                    bot.getRepresentation() + " moved or readied its army toward "
                            + enemy.getRepresentation()
                            + ". Battle resolution remains TODO.");
            return true;
        }
        return false;
    }

    private static int getArmySize(Player bot) {
        return bot.getArmy1().getInfantry();
    }

    private static int getRealmArmyStrength(Player realm) {
        int strength = realm.getArmy1().getInfantry()
                + realm.getArmy1().getCavalry()
                + realm.getArmy1().getArtillery();
        strength += realm.getArmy2().getInfantry()
                + realm.getArmy2().getCavalry()
                + realm.getArmy2().getArtillery();
        strength += realm.getArmy3().getInfantry()
                + realm.getArmy3().getCavalry()
                + realm.getArmy3().getArtillery();
        strength += realm.getManpowerAvailable();
        return Math.max(1, strength);
    }

    private static void ensureBotArmyInOwnOrEnemyArea(Player bot, Game game, Player enemy) {
        if (bot.getArmy1().getLocation() != null) {
            return;
        }
        List<String> enemyAreas = new ArrayList<>();
        for (String province : enemy.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area != null && !enemyAreas.contains(area.getId())) {
                enemyAreas.add(area.getId());
            }
        }
        List<String> botAreas = new ArrayList<>();
        for (String province : bot.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area != null && !botAreas.contains(area.getId())) {
                botAreas.add(area.getId());
            }
        }
        Collections.sort(botAreas);
        for (String botArea : botAreas) {
            AreaModel area = Mapper.getAreas().get(botArea);
            for (String border : area.getBorders()) {
                if (enemyAreas.contains(border)) {
                    bot.getArmy1().setLocation(botArea);
                    return;
                }
            }
        }
        if (!botAreas.isEmpty()) {
            bot.getArmy1().setLocation(botAreas.getFirst());
        }
    }

    private static String getPreferredAreaNearEnemy(Player bot, Player enemy) {
        List<String> enemyAreas = new ArrayList<>();
        for (String province : enemy.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area != null && !enemyAreas.contains(area.getId())) {
                enemyAreas.add(area.getId());
            }
        }
        Collections.sort(enemyAreas);
        if (!enemyAreas.isEmpty()) {
            return enemyAreas.getFirst();
        }
        return bot.getArmy1().getLocation();
    }
}
