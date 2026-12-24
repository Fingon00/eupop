package ootie.service.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.events.interaction.GenericInteractionCreateEvent;
import ootie.game.Force;
import ootie.game.Player;
import ootie.message.MessageHelper;
import ootie.service.emoji.DiceEmojis;

public class RollCombatDiceService {

    public static int getHitsFromRoll(Force force, List<String> results, boolean doubleCountHollows) {
        int hits = 0;
        int x = doubleCountHollows ? 2 : 1;
        hits = Math.min(
                force.getInfantry(),
                Collections.frequency(results, "infantry") + Collections.frequency(results, "infantry_hollow") * x);
        hits = Math.min(force.getCavalry(), Collections.frequency(results, "cavalry"));
        hits = Math.min(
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
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                player.getRepresentation() + " rolled " + diceCount + " " + diceType + " " + diceNoun + ":\n"
                        + String.join(" ", emojis));
        return results;
    }
}
