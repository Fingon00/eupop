package ootie.service.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.events.interaction.GenericInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Army;
import ootie.game.Fleet;
import ootie.game.Force;
import ootie.game.ForceDice;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.CharacterModel;
import ootie.service.emoji.DiceEmojis;
import ootie.service.emoji.MiscEmojis;

public class RollCombatDiceService {

    @ButtonHandler("rollCombat_")
    public static void rollCombat(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String area = buttonID.substring("rollCombat_".length());
        Player activePlayer = game.getActivePlayer();
        if (activePlayer == null) {
            MessageHelper.sendMessageToChannel(
                    event.getMessageChannel(), "Combat cannot be rolled: there is no active player.");
            return;
        }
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

        Player defender = game.getPlayerByRealmOrColor(realmOfMD);
        resolveHits(game, defender, area, hitsAP, event.getMessageChannel());
        resolveHits(game, activePlayer, area, hitsMD, event.getMessageChannel());
    }

    private static void resolveHits(Game game, Player target, String area, int hits, MessageChannel channel) {
        if (hits == 0) {
            return;
        }
        if (target == null || target.isBot()) {
            AutoAssignment assignment = autoAssignHits(game, target, area, hits);
            String targetName = target == null ? "the NPC force" : target.getRepresentation();
            MessageHelper.sendMessageToChannel(
                    channel,
                    "Auto-assigned " + assignment.assignedHits() + " of " + hits + " hit(s) to "
                            + targetName + " in " + area + ": " + assignment.summary()
                            + unassignedHits(assignment.remainingHits()));
            return;
        }

        AutoAssignment preview = planAutoAssignment(game, target, area, hits);
        List<Button> buttons = List.of(
                Buttons.green(
                        combatButtonId(target, "combatAuto_", area, hits),
                        "Auto-assign " + hits + " hit(s)",
                        MiscEmojis.battle_action.toString()),
                Buttons.blue(
                        combatButtonId(target, "combatManual_", area, hits),
                        "Assign manually",
                        MiscEmojis.skull.toString()));
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(),
                target.getRepresentation() + " must assign " + hits + " combat hit(s) in " + area
                        + ".\n**Auto-assign preview:** " + preview.summary()
                        + unassignedHits(preview.remainingHits()),
                buttons);
    }

    @ButtonHandler("combatAuto_")
    public static void autoAssignCombatHits(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        CombatRequest request = parseCombatRequest(buttonID, "combatAuto_", false, event);
        if (request == null) {
            return;
        }
        Helper.deleteButtons(event);
        AutoAssignment assignment = autoAssignHits(game, player, request.area(), request.hits());
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                "Auto-assigned " + assignment.assignedHits() + " of " + request.hits()
                        + " hit(s) in " + request.area() + ": " + assignment.summary()
                        + unassignedHits(assignment.remainingHits()));
    }

    @ButtonHandler("combatManual_")
    public static void beginManualHitAssignment(
            Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        CombatRequest request = parseCombatRequest(buttonID, "combatManual_", false, event);
        if (request == null) {
            return;
        }
        Helper.deleteButtons(event);
        sendManualAssignmentPrompt(game, player, request.area(), request.hits(), "Choose a unit for each hit.");
    }

    @ButtonHandler("combatAssign_")
    public static void assignCombatHit(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        CombatRequest request = parseCombatRequest(buttonID, "combatAssign_", true, event);
        if (request == null) {
            return;
        }

        Helper.deleteButtons(event);
        Casualty casualty = getAvailableCasualties(game, player, request.area()).stream()
                .filter(option -> option.id().equals(request.casualtyId()))
                .findFirst()
                .orElse(null);
        if (casualty == null || !applyCasualty(game, player, request.area(), casualty.id())) {
            MessageHelper.sendMessageToChannel(
                    event.getMessageChannel(),
                    "That unit is no longer available to take a hit in " + request.area() + ".");
            sendManualAssignmentPrompt(
                    game, player, request.area(), request.hits(), "Choose an available unit for each hit.");
            return;
        }

        int hitsRemaining = request.hits() - 1;
        String assignmentMessage = casualty.label() + " took 1 hit in " + request.area() + ".";
        if (hitsRemaining > 0) {
            sendManualAssignmentPrompt(
                    game,
                    player,
                    request.area(),
                    hitsRemaining,
                    assignmentMessage + " " + hitsRemaining + " hit(s) remain.");
        } else {
            MessageHelper.sendMessageToChannel(
                    event.getMessageChannel(), assignmentMessage + " All hits are assigned.");
        }
    }

    private static void sendManualAssignmentPrompt(Game game, Player player, String area, int hits, String message) {
        List<Button> buttons = getAvailableCasualties(game, player, area).stream()
                .map(casualty -> Buttons.red(
                        combatButtonId(player, "combatAssign_", area, hits) + "_" + casualty.id(),
                        casualty.label() + " (" + casualty.count() + ")",
                        casualtyEmoji(casualty.id())))
                .toList();
        if (buttons.isEmpty()) {
            MessageHelper.sendMessageToChannel(
                    game.getActionsChannel(), message + " No units remain; " + hits + " hit(s) could not be assigned.");
            return;
        }
        MessageHelper.sendMessageToChannel(game.getActionsChannel(), message, buttons);
    }

    static AutoAssignment autoAssignHits(Game game, Player target, String area, int hits) {
        AutoAssignment planned = planAutoAssignment(game, target, area, hits);
        List<PlannedCasualty> applied = new ArrayList<>();
        int hitsRemaining = hits;
        for (PlannedCasualty casualty : planned.assignments()) {
            for (int i = 0; i < casualty.count(); i++) {
                if (!applyCasualty(game, target, area, casualty.id())) {
                    return createAutoAssignment(hitsRemaining, applied);
                }
                addPlannedCasualty(applied, casualty.id(), casualty.label());
                hitsRemaining--;
            }
        }
        return createAutoAssignment(hitsRemaining, applied);
    }

    static AutoAssignment planAutoAssignment(Game game, Player target, String area, int hits) {
        List<Casualty> candidates = getAvailableCasualties(game, target, area);
        int startingDamagedHeavyShips = 0;
        int newlyDamagedHeavyShips = 0;
        if (target != null && !Mapper.getAreas().containsKey(area)) {
            Fleet fleet = target.getFleet();
            startingDamagedHeavyShips =
                    Math.min(Math.max(0, fleet.getDamagedHeavyShips()), Math.max(0, fleet.getHeavyShips()));
            if (candidates.stream().noneMatch(casualty -> "hx".equals(casualty.id()))) {
                candidates.add(new Casualty("hx", "Destroy a damaged heavy ship", 0));
            }
        }

        int hitsRemaining = hits;
        List<PlannedCasualty> assignments = new ArrayList<>();
        for (Casualty candidate : candidates) {
            int available = candidate.count();
            if ("hx".equals(candidate.id()) && target != null) {
                available = Math.min(
                        Math.max(0, target.getFleet().getHeavyShips()),
                        startingDamagedHeavyShips + newlyDamagedHeavyShips);
            }
            int amount = Math.min(available, hitsRemaining);
            if (amount > 0) {
                addPlannedCasualty(assignments, candidate.id(), candidate.label(), amount);
                hitsRemaining -= amount;
                if ("hd".equals(candidate.id())) {
                    newlyDamagedHeavyShips += amount;
                }
            }
        }
        return createAutoAssignment(hitsRemaining, assignments);
    }

    private static AutoAssignment createAutoAssignment(int remainingHits, List<PlannedCasualty> assignments) {
        int assignedHits = assignments.stream().mapToInt(PlannedCasualty::count).sum();
        String summary = assignments.isEmpty()
                ? "no units were available"
                : String.join(
                        ", ",
                        assignments.stream()
                                .map(assignment -> casualtyEmoji(assignment.id()) + " " + assignment.label() + " x"
                                        + assignment.count())
                                .toList());
        return new AutoAssignment(assignedHits, remainingHits, summary, assignments);
    }

    private static void addPlannedCasualty(List<PlannedCasualty> assignments, String casualtyId, String label) {
        addPlannedCasualty(assignments, casualtyId, label, 1);
    }

    private static void addPlannedCasualty(
            List<PlannedCasualty> assignments, String casualtyId, String label, int amount) {
        for (int i = 0; i < assignments.size(); i++) {
            PlannedCasualty current = assignments.get(i);
            if (current.id().equals(casualtyId)) {
                assignments.set(i, new PlannedCasualty(casualtyId, label, current.count() + amount));
                return;
            }
        }
        assignments.add(new PlannedCasualty(casualtyId, label, amount));
    }

    private static String casualtyEmoji(String casualtyId) {
        return switch (casualtyId) {
            case "rebel" -> MiscEmojis.rebel_unit.toString();
            case "pirate" -> MiscEmojis.pirate.toString();
            case "si" -> MiscEmojis.infantry.toString();
            case "hd", "hx", "g", "fls", "ls" -> MiscEmojis.ship.toString();
            default ->
                switch (casualtyId.charAt(1)) {
                    case 'i' -> MiscEmojis.infantry.toString();
                    case 'c' -> MiscEmojis.cavalry.toString();
                    case 'a' -> MiscEmojis.artillery.toString();
                    default -> "";
                };
        };
    }

    private static List<Casualty> getAvailableCasualties(Game game, Player target, String area) {
        List<Casualty> casualties = new ArrayList<>();
        if (target == null) {
            boolean landBattle = Mapper.getAreas().containsKey(area);
            List<String> npcUnits = landBattle ? game.getRebels() : game.getPirates();
            String npcUnitId = landBattle ? "rebel" : "pirate";
            String npcLabel = landBattle ? "Rebel" : "Pirate";
            int count = (int) npcUnits.stream()
                    .filter(unit -> unit.equalsIgnoreCase(area))
                    .count();
            if (count > 0) {
                casualties.add(new Casualty(npcUnitId, npcLabel, count));
            }
            return casualties;
        }

        if (Mapper.getAreas().containsKey(area)) {
            addArmyCasualties(casualties, target, area, "allied");
            addArmyCasualties(casualties, target, area, "mercenary");
            if (target.getSingularInfantry().stream().anyMatch(infantry -> infantry.equalsIgnoreCase(area))) {
                casualties.add(
                        new Casualty("si", "Independent infantry", countInArea(target.getSingularInfantry(), area)));
            }
            addArmyCasualties(casualties, target, area, "regular");
            return casualties;
        }

        Fleet fleet = target.getFleet();
        if (area.equalsIgnoreCase(fleet.getLocation())) {
            int damagedHeavyShips =
                    Math.min(Math.max(0, fleet.getDamagedHeavyShips()), Math.max(0, fleet.getHeavyShips()));
            int undamagedHeavyShips = Math.max(0, fleet.getHeavyShips()) - damagedHeavyShips;
            if (undamagedHeavyShips > 0) {
                casualties.add(new Casualty("hd", "Damage a heavy ship", undamagedHeavyShips));
            }
            if (fleet.getGalleys() > 0) {
                casualties.add(new Casualty("g", "Galley", fleet.getGalleys()));
            }
            if (fleet.getLightShips() > 0) {
                casualties.add(new Casualty("fls", "Fleet light ship", fleet.getLightShips()));
            }
        }
        int[] lightShips = findLightShips(target, area);
        if (lightShips != null && lightShips.length > 0 && lightShips[0] > 0) {
            casualties.add(new Casualty("ls", "Light ship", lightShips[0]));
        }
        int damagedHeavyShips = Math.min(Math.max(0, fleet.getDamagedHeavyShips()), Math.max(0, fleet.getHeavyShips()));
        if (area.equalsIgnoreCase(fleet.getLocation()) && damagedHeavyShips > 0) {
            casualties.add(new Casualty("hx", "Destroy a damaged heavy ship", damagedHeavyShips));
        }
        return casualties;
    }

    private static void addArmyCasualties(List<Casualty> casualties, Player player, String area, String allegiance) {
        for (String[] unit : List.of(
                new String[] {"Infantry", "i"}, new String[] {"Cavalry", "c"}, new String[] {"Artillery", "a"})) {
            for (int armyIndex = 1; armyIndex <= 3; armyIndex++) {
                Army army = getArmy(player, armyIndex);
                if (area.equalsIgnoreCase(army.getLocation())) {
                    addArmyCasualty(casualties, army, allegiance, armyIndex, unit[0], unit[1]);
                }
            }
        }
    }

    private static void addArmyCasualty(
            List<Casualty> casualties, Army army, String allegiance, int armyIndex, String unitName, String unitCode) {
        int count = getArmyUnitCount(army, allegiance, unitCode);
        if (count <= 0) {
            return;
        }
        String name = "regular".equals(allegiance) ? unitName : capitalize(allegiance) + " " + unitName.toLowerCase();
        casualties.add(new Casualty(
                allegianceCode(allegiance) + unitCode + armyIndex, name + " (Army " + armyIndex + ")", count));
    }

    private static int getArmyUnitCount(Army army, String allegiance, String unitCode) {
        return switch (allegiance + unitCode) {
            case "alliedi" -> army.getAlliedInfantry();
            case "alliedc" -> army.getAlliedCavalry();
            case "allieda" -> army.getAlliedArtillery();
            case "mercenaryi" -> army.getMercenaryInfantry();
            case "mercenaryc" -> army.getMercenaryCavalry();
            case "mercenarya" -> army.getMercenaryArtillery();
            case "regulari" -> army.getInfantry();
            case "regularc" -> army.getCavalry();
            case "regulara" -> army.getArtillery();
            default -> 0;
        };
    }

    private static boolean applyCasualty(Game game, Player target, String area, String casualtyId) {
        if (target == null) {
            List<String> npcUnits = "rebel".equals(casualtyId) ? game.getRebels() : game.getPirates();
            return removeOneInArea(npcUnits, area);
        }
        switch (casualtyId) {
            case "si" -> {
                return removeOneInArea(target.getSingularInfantry(), area);
            }
            case "hd" -> {
                Fleet fleet = target.getFleet();
                int damagedHeavyShips = Math.max(0, fleet.getDamagedHeavyShips());
                if (!area.equalsIgnoreCase(fleet.getLocation()) || fleet.getHeavyShips() <= damagedHeavyShips) {
                    return false;
                }
                fleet.setDamagedHeavyShips(damagedHeavyShips + 1);
                return true;
            }
            case "g" -> {
                Fleet fleet = target.getFleet();
                if (!area.equalsIgnoreCase(fleet.getLocation()) || fleet.getGalleys() <= 0) {
                    return false;
                }
                fleet.setGalleys(fleet.getGalleys() - 1);
                return true;
            }
            case "fls" -> {
                Fleet fleet = target.getFleet();
                if (!area.equalsIgnoreCase(fleet.getLocation()) || fleet.getLightShips() <= 0) {
                    return false;
                }
                fleet.setLightShips(fleet.getLightShips() - 1);
                return true;
            }
            case "ls" -> {
                int[] ships = findLightShips(target, area);
                if (ships == null || ships.length == 0 || ships[0] <= 0) {
                    return false;
                }
                ships[0]--;
                if (ships.length > 1 && ships[1] > 0) {
                    ships[1]--;
                }
                return true;
            }
            case "hx" -> {
                Fleet fleet = target.getFleet();
                if (!area.equalsIgnoreCase(fleet.getLocation())
                        || fleet.getHeavyShips() <= 0
                        || fleet.getDamagedHeavyShips() <= 0) {
                    return false;
                }
                fleet.setHeavyShips(fleet.getHeavyShips() - 1);
                fleet.setDamagedHeavyShips(fleet.getDamagedHeavyShips() - 1);
                return true;
            }
            default -> {
                if (casualtyId.length() != 3) {
                    return false;
                }
                String allegiance = allegianceName(casualtyId.substring(0, 1));
                String unitCode = casualtyId.substring(1, 2);
                int armyIndex = Character.digit(casualtyId.charAt(2), 10);
                if (allegiance == null || armyIndex < 1 || armyIndex > 3) {
                    return false;
                }
                Army army = getArmy(target, armyIndex);
                if (!area.equalsIgnoreCase(army.getLocation()) || getArmyUnitCount(army, allegiance, unitCode) <= 0) {
                    return false;
                }
                adjustArmyUnitCount(army, allegiance, unitCode, -1);
                return true;
            }
        }
    }

    private static void adjustArmyUnitCount(Army army, String allegiance, String unitCode, int amount) {
        switch (allegiance + unitCode) {
            case "alliedi" -> army.setAlliedInfantry(army.getAlliedInfantry() + amount);
            case "alliedc" -> army.setAlliedCavalry(army.getAlliedCavalry() + amount);
            case "allieda" -> army.setAlliedArtillery(army.getAlliedArtillery() + amount);
            case "mercenaryi" -> army.setMercenaryInfantry(army.getMercenaryInfantry() + amount);
            case "mercenaryc" -> army.setMercenaryCavalry(army.getMercenaryCavalry() + amount);
            case "mercenarya" -> army.setMercenaryArtillery(army.getMercenaryArtillery() + amount);
            case "regulari" -> army.setInfantry(army.getInfantry() + amount);
            case "regularc" -> army.setCavalry(army.getCavalry() + amount);
            case "regulara" -> army.setArtillery(army.getArtillery() + amount);
        }
    }

    private static CombatRequest parseCombatRequest(
            String buttonID, String prefix, boolean hasCasualtyId, ButtonInteractionEvent event) {
        String payload = buttonID.substring(prefix.length());
        int casualtySeparator = hasCasualtyId ? payload.lastIndexOf('_') : -1;
        if (hasCasualtyId && casualtySeparator < 1) {
            MessageHelper.sendMessageToChannel(event.getMessageChannel(), "Unable to process this combat assignment.");
            return null;
        }
        String casualtyId = hasCasualtyId ? payload.substring(casualtySeparator + 1) : null;
        String requestPayload = hasCasualtyId ? payload.substring(0, casualtySeparator) : payload;
        int hitsSeparator = requestPayload.lastIndexOf('_');
        if (hitsSeparator < 1) {
            MessageHelper.sendMessageToChannel(event.getMessageChannel(), "Unable to process this combat assignment.");
            return null;
        }
        try {
            String area = requestPayload.substring(0, hitsSeparator);
            int hits = Integer.parseInt(requestPayload.substring(hitsSeparator + 1));
            if (area.isBlank() || hits < 1 || (hasCasualtyId && casualtyId.isBlank())) {
                throw new NumberFormatException("Invalid combat assignment");
            }
            return new CombatRequest(area, hits, casualtyId);
        } catch (NumberFormatException error) {
            MessageHelper.sendMessageToChannel(event.getMessageChannel(), "Unable to process this combat assignment.");
            return null;
        }
    }

    private static String combatButtonId(Player player, String action, String area, int hits) {
        return player.getRealmCheckerPrefix() + action + area + "_" + hits;
    }

    private static String unassignedHits(int hits) {
        return hits == 0 ? "" : " " + hits + " hit(s) could not be assigned because no units remain.";
    }

    private static Army getArmy(Player player, int armyIndex) {
        return switch (armyIndex) {
            case 1 -> player.getArmy1();
            case 2 -> player.getArmy2();
            case 3 -> player.getArmy3();
            default -> throw new IllegalArgumentException("Invalid army index: " + armyIndex);
        };
    }

    private static String allegianceCode(String allegiance) {
        return switch (allegiance) {
            case "allied" -> "a";
            case "mercenary" -> "m";
            case "regular" -> "n";
            default -> throw new IllegalArgumentException("Invalid unit allegiance: " + allegiance);
        };
    }

    private static String allegianceName(String code) {
        return switch (code) {
            case "a" -> "allied";
            case "m" -> "mercenary";
            case "n" -> "regular";
            default -> null;
        };
    }

    private static String capitalize(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static int countInArea(List<String> units, String area) {
        return (int) units.stream().filter(unit -> unit.equalsIgnoreCase(area)).count();
    }

    private static boolean removeOneInArea(List<String> units, String area) {
        for (int i = 0; i < units.size(); i++) {
            if (units.get(i).equalsIgnoreCase(area)) {
                units.remove(i);
                return true;
            }
        }
        return false;
    }

    private static int[] findLightShips(Player player, String area) {
        return player.getLightShips().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(area))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private record Casualty(String id, String label, int count) {}

    private record CombatRequest(String area, int hits, String casualtyId) {}

    record AutoAssignment(int assignedHits, int remainingHits, String summary, List<PlannedCasualty> assignments) {}

    private record PlannedCasualty(String id, String label, int count) {}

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
                int[] lightShips = findLightShips(player, area);
                if (lightShips != null && lightShips.length > 0) {
                    force.setNonHeavyShips(lightShips[0]);
                }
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
        if (player != null) {
            rep = player.getRepresentation();
        }
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                rep + " rolled " + diceCount + " " + diceType + " " + diceNoun + ":\n" + String.join(" ", emojis));
        return results;
    }
}
