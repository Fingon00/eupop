package ootie.service.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.events.interaction.GenericInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Army;
import ootie.game.Force;
import ootie.game.ForceDice;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.CharacterModel;
import ootie.service.emoji.DiceEmojis;

public class RollCombatDiceService {

    @ButtonHandler("rollCombat_")
    public static void rollCombat(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String area = buttonID.split("_")[1];
        Player activePlayer = game.getActivePlayer();
        String realmOfMD = game.getMainDefender(area);
        ForceDice diceAP = getForceDice(game, area, activePlayer.getRealm());
        ForceDice diceMD = getForceDice(game, area, realmOfMD);
        Force activePlayerForce = getForce(game, area, activePlayer.getRealm());
        Force mdForce = getForce(game, area, realmOfMD);
        Player md = game.getPlayerByRealmOrColor(realmOfMD);
        boolean tJWorks = !activePlayer.getIdeas().contains("MIL-Line-Infantry")
                && (md == null || !md.getIdeas().contains("MIL-Line-Infantry"));
        boolean doubleCountAP = (tJWorks && activePlayer.getIdeas().contains("MIL-Tercios-Janissaries"))
                || activePlayer.getIdeas().contains("MIL-Line-Infantry");
        boolean doubleCountMD = md != null
                && ((tJWorks && md.getIdeas().contains("MIL-Tercios-Janissaries"))
                        || md.getIdeas().contains("MIL-Line-Infantry"));
        List<String> resultsAP = rollAllDice(
                activePlayer, diceAP.getInfantryDice(), diceAP.getCavalryDice(), diceAP.getArtilleryDice(), event);
        List<String> resultsMD =
                rollAllDice(md, diceMD.getInfantryDice(), diceMD.getCavalryDice(), diceMD.getArtilleryDice(), event);
        int hitsAP = getHitsFromRoll(activePlayerForce, resultsAP, doubleCountAP);
        int hitsMD = getHitsFromRoll(mdForce, resultsMD, doubleCountMD);
    }

    public static CharacterModel getLeaderForBattle(String realm, String area, Game game) {
        Player pr = game.getPlayerByRealmOrColor(realm);
        CharacterModel characterM = Mapper.getCharacters().get(game.getStoredValue("nprLeader" + area));
        if (pr != null) {
            if (area.equalsIgnoreCase(pr.getArmy1().getLocation())) {
                characterM = Mapper.getCharacters().get(pr.getArmy1().getLeader());
            }
            if (area.equalsIgnoreCase(pr.getArmy2().getLocation())) {
                characterM = Mapper.getCharacters().get(pr.getArmy2().getLeader());
            }
            if (area.equalsIgnoreCase(pr.getArmy3().getLocation())) {
                characterM = Mapper.getCharacters().get(pr.getArmy3().getLeader());
            }
            if (area.equalsIgnoreCase(pr.getFleet().getLocation())) {
                characterM = Mapper.getCharacters().get(pr.getFleet().getLeader());
            }
        }

        return characterM;
    }

    public static ForceDice getForceDice(Game game, String area, String realm) {
        ForceDice dice = new ForceDice();
        int defaultDice = 3;
        Player pr = game.getPlayerByRealmOrColor(realm);
        if (pr != null && pr.isBot()) {
            defaultDice = 5;
            for (String idea : pr.getIdeas()) {
                if (idea.contains("MIL-")) {
                    defaultDice++;
                    break;
                }
            }
        }
        dice.setInfantryDice(Mapper.getAreas().containsKey(area) ? defaultDice : 0);
        dice.setArtilleryDice(Mapper.getAreas().containsKey(area) ? 0 : 3);
        CharacterModel characterModel = getLeaderForBattle(realm, area, game);
        if (characterModel != null) {
            dice.setArtilleryDice(dice.getArtilleryDice() + characterModel.getArtilleryDice());
            dice.setCavalryDice(dice.getCavalryDice() + characterModel.getCavDice());
            dice.setInfantryDice(dice.getInfantryDice() + characterModel.getInfantryDice());
        }
        return dice;
    }

    public static Force getForce(Game game, String area, String realm) {
        Force force = new Force();
        Player player = game.getPlayerByRealmOrColor(realm);
        if (player != null) {
            if (Mapper.getAreas().get(area) != null) {
                force.setInfantry(Collections.frequency(player.getSingularInfantry(), area));
                fillForceWithArmy(force, area, player.getArmy1());
                fillForceWithArmy(force, area, player.getArmy2());
                fillForceWithArmy(force, area, player.getArmy3());
            } else {
                force.setNonHeavyShips(player.getLightShips().get(area)[0]);
                if (area.equalsIgnoreCase(player.getFleet().getLocation())) {
                    force.setNonHeavyShips(force.getNonHeavyShips()
                            + player.getFleet().getGalleys()
                            + player.getFleet().getLightShips());
                    force.setHeavyShips(player.getFleet().getHeavyShips());
                }
            }
        } else {
            force.setInfantry(Collections.frequency(game.getRebels(), area));
            force.setNonHeavyShips(Collections.frequency(game.getPirates(), area));
        }
        return force;
    }

    public static void fillForceWithArmy(Force force, String area, Army army) {
        if (area.equalsIgnoreCase(army.getLocation())) {
            force.setInfantry(
                    force.getInfantry() + army.getInfantry() + army.getAlliedInfantry() + army.getMercenaryInfantry());
            force.setArtillery(force.getArtillery()
                    + army.getArtillery()
                    + army.getAlliedArtillery()
                    + army.getMercenaryArtillery());
            force.setCavalry(
                    force.getCavalry() + army.getCavalry() + army.getAlliedCavalry() + army.getMercenaryCavalry());
        }
    }

    public static int getHitsFromRoll(Force force, List<String> results, boolean doubleCountHollows) {
        int hits = 0;
        int x = doubleCountHollows ? 2 : 1;
        hits = Math.min(
                force.getInfantry(),
                Collections.frequency(results, "infantry") + Collections.frequency(results, "infantry_hollow") * x);
        hits += Math.min(force.getCavalry(), Collections.frequency(results, "cavalry"));
        hits += Math.min(
                force.getArtillery() + force.getHeavyShips() + force.getNonHeavyShips(),
                Collections.frequency(results, "artillery"));
        hits += force.getHeavyShips();
        return hits;
    }

    public static List<String> rollAllDice(
            Player player, int infantryDice, int cavalryDice, int artDice, GenericInteractionCreateEvent event) {
        List<String> results = new ArrayList<>();
        results.addAll(rollSpecificDice(player, infantryDice, "infantry", event));
        results.addAll(rollSpecificDice(player, cavalryDice, "cavalry", event));
        results.addAll(rollSpecificDice(player, artDice, "artillery", event));
        return results;
    }

    public static List<String> rollSpecificDice(
            Player player, int diceCount, String diceType, GenericInteractionCreateEvent event) {
        if (diceCount < 1) {
            return new ArrayList<>();
        }
        List<Integer> rawDice = IntStream.range(0, diceCount)
                .mapToObj(roll -> ThreadLocalRandom.current().nextInt(1, 7))
                .toList();
        List<String> emojis = rawDice.stream()
                .map(roll -> DiceEmojis.getDieEmoji(diceType, roll))
                .toList();
        List<String> results = rawDice.stream()
                .map(roll -> DiceEmojis.getDieResult(diceType, roll))
                .toList();
        String diceNoun = diceCount == 1 ? "die" : "dice";
        String rep = "The NPR/Rebels";
        if(player != null){
            player.getRepresentation();
        }
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                rep + " rolled " + diceCount + " " + diceType + " " + diceNoun + ":\n"
                        + String.join(" ", emojis));
        return results;
    }
}
