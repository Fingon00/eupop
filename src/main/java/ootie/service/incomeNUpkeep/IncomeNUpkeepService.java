package ootie.service.incomeNUpkeep;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Army;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.CharacterModel;
import ootie.model.RealmModel;
import ootie.service.cleanup.CleanupService;
import ootie.service.emoji.MiscEmojis;

public class IncomeNUpkeepService {

    public static void startPhase4(Game game) {
        List<Button> buttons = new ArrayList<>();
        buttons.add(Buttons.green("cutCosts", "Cut costs"));
        buttons.add(Buttons.blue("collectIncome", "Collect Income, Monarch Power, & Prestige"));
        String msg = game.getPing()
                + " use the buttons to cut costs and then collect income. The next phase will start once everyone has done this.";
        MessageHelper.sendMessageToChannel(game.getActionsChannel(), msg, buttons);
    }

    @ButtonHandler("collectIncome")
    public static void collectIncome(Game game, Player player, ButtonInteractionEvent event) {
        int income = getIncome(game, player);
        int costs = getCosts(game, player);

        int netIncome = income - costs;
        if (player.getDucats() + netIncome < 0) {
            List<Button> buttons = new ArrayList<>();
            buttons.add(Buttons.green("takeLoan", "Take Loan"));
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation()
                            + " your costs are greater than your income and current wealth. Either cut more costs or take on loans, then try pressing the collect income button again.",
                    buttons);
            return;
        } else {
            player.setDucats(player.getDucats() + netIncome);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " had " + costs + " ducats in costs and " + income
                            + " ducats in income, resulting in a net income of " + netIncome + " ducats ("
                            + (player.getDucats() - netIncome) + " -> " + player.getDucats() + ").");
        }

        if (player.getDucats() > 49) {
            // TODO: Corruption buttons
            List<Button> buttons = new ArrayList<>();
            buttons.add(Buttons.green("resolveCorruption_reduce_49", "Reduce Down to 49 Ducats"));
            for (int x = 59; x < 209; x += 10) {
                if (player.getDucats() > x) {
                    buttons.add(Buttons.green(
                            "resolveCorruption_reduce_" + x, "Reduce Down to " + x + " Ducats and Pay Costs"));
                }
            }
            buttons.add(Buttons.red("resolveCorruption_payCosts", "Pay Full Costs"));
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation()
                            + " your ducats are above the corruption threshold, and you must choose to either lose ducats so you're below the threshold or pay 1 Admin Power/Loan per 10 ducats (rounded up) above 49.",
                    buttons);
        } else {
            collectMonarchPower(game, player);
        }
    }

    @ButtonHandler("resolveFurtherCorruption_")
    public static void resolveFurtherCorruption(
            Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String type = buttonID.split("_")[1];

        if ("loan".equalsIgnoreCase(type)) {
            player.setLoans(player.getLoans() + 1);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " took on " + 1 + " loan due to corruption.");
        } else {
            if (player.getAdminPower() < 1) {
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation()
                                + " you cannot choose this option because you do not have any admin power.");
                return;
            }
            player.adjustMonarchPower("admin", -1, "corruption.");
        }
        Helper.deleteButtons(event);
        collectMonarchPower(game, player);
    }

    @ButtonHandler("resolveCorruption_")
    public static void resolveCorruption(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String type = buttonID.split("_")[1];
        if ("reduce".equalsIgnoreCase(type)) {
            int ducats = Integer.parseInt(buttonID.split("_")[2]);
            player.setDucats(ducats);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " reduced their ducats down to " + ducats
                            + " to reduce corruption costs.");
        }
        Helper.deleteButtons(event);

        if (player.getDucats() < 49) {
            collectMonarchPower(game, player);
            return;
        }

        if (player.getDucats() < 59) {
            List<Button> buttons = new ArrayList<>();
            buttons.add(Buttons.red("resolveFurtherCorruption_loan", "Gain Loan"));
            buttons.add(Buttons.green("resolveFurtherCorruption_admin", "Pay 1 Admin Power"));
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation()
                            + " your ducats are above the corruption threshold, and you must choose to either lose an admin power or take a loan.",
                    buttons);
            return;
        } else {
            int neededAdminPower = (player.getDucats() - 40) / 10;
            int loans = Math.max(neededAdminPower - player.getAdminPower(), 0);
            if (loans > 0) {
                player.setLoans(player.getLoans() + loans);
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation() + " took on " + loans + " loans due to corruption.");
            }
            int paidAdminPower = neededAdminPower - loans;
            player.adjustMonarchPower("admin", -1 * paidAdminPower, "corruption.");
            collectMonarchPower(game, player);
        }
    }

    public static void collectMonarchPower(Game game, Player player) {
        int diploBoost = player == game.getPapalController() ? 1 : 0;
        int militaryBoost = 0;
        int adminBoost = 0;

        CharacterModel ruler = Mapper.getCharacters().get(player.getRuler());
        if (ruler == null) {
            diploBoost++;
            militaryBoost++;
            adminBoost++;
        } else {
            diploBoost += ruler.getDiploPower();
            militaryBoost += ruler.getMilitaryPower();
            adminBoost += ruler.getAdminPower();
        }

        int stability = player.getStability();
        int wildBoost = stability == 3 ? 1 : 0;
        wildBoost += stability > 0 && player.getIdeas().contains("ADM-Absolute-Monarchy") ? 2 : 0;
        int wildLoss = stability == -3 ? 1 : 0;

        if (player.getRealm().equalsIgnoreCase(game.getEmperorer())) {
            int authority = game.getImperialAuthority();
            diploBoost += (authority > 1 ? 1 : 0) + (authority > 5 ? 1 : 0);
            militaryBoost += authority > 3 ? 1 : 0;
        }

        CharacterModel diploAdvisor = Mapper.getCharacters().get(player.getDiploAdvisor());
        if (diploAdvisor != null) {
            diploBoost += diploAdvisor.getDiploPower();
        }
        CharacterModel adminAdvisor = Mapper.getCharacters().get(player.getAdminAdvisor());
        if (adminAdvisor != null) {
            adminBoost += adminAdvisor.getAdminPower();
        }
        CharacterModel militaryAdvisor = Mapper.getCharacters().get(player.getMilitaryAdvisor());
        if (militaryAdvisor != null) {
            militaryBoost += militaryAdvisor.getMilitaryPower();
        }

        player.adjustMonarchPower("diplo", diploBoost, "collecting Monarch Power");
        player.adjustMonarchPower("military", militaryBoost, "collecting Monarch Power");
        player.adjustMonarchPower("admin", adminBoost, "collecting Monarch Power");
        sendWildPowerChoices(player, true, wildBoost);
        sendWildPowerChoices(player, false, wildLoss);
        scorePrestige(game, player);
        if (wildBoost + wildLoss > 0) {
            game.increaseWaitCount(player, wildLoss + wildBoost);
        } else {
            game.setStoredValue(
                    "doneGainingMonarchPower",
                    game.getStoredValue("doneGainingMonarchPower") + "_" + player.getRealm());
            checkIfDoneGainingMonarchPower(game);
        }
    }

    public static void scorePrestige(Game game, Player player) {
        if (game.isUncontestedPapalController(player)) {
            int amount = Math.min(3, game.getCatholicPRRealms().size());
            player.scorePrestige(amount, "being the uncontested Papal Controller.");
        }
        if (player.getRealm().equalsIgnoreCase(game.getEmperorer()) && game.getImperialAuthority() == 6) {
            player.scorePrestige(1, "being the Emperor while imperial authority is at 6.");
        }
        if (player.getStability() > 0 && player.getIdeas().contains("ADM-Absolute-Monarchy")) {
            player.scorePrestige(1, "having an Absolute Monarchy and positive stability.");
        }

        if (game.getCrusadeTokenArea() != null && !game.getCrusadeTokenArea().isEmpty()) {
            String area = game.getCrusadeTokenArea();
            if (game.getCommittedToCrusadeRealms().isEmpty()) {
                Player pope = game.getPapalController();
                pope.scorePrestige(-2, "noone being committed to the crusade.");
            } else {
                boolean anyMuslims = false;
                AreaModel areaM = Mapper.getAreas().get(area);
                for (String prov : areaM.getProvinces()) {
                    if (player.getAllProvinces(true).contains(prov)) {
                        continue;
                    }
                    String realm = Helper.getRealmOfProvinceOwner(game, prov);
                    Player p2 = game.getPlayerByRealmOrColor(realm);
                    if (p2 != null) {
                        if (!p2.getStateReligion().equalsIgnoreCase("Muslim")) {
                            anyMuslims = true;
                            break;
                        }
                    } else {
                        RealmModel rM = Mapper.getRealms().get(realm);
                        if (!rM.getStartingReligion1444().equalsIgnoreCase("Muslim")) {
                            anyMuslims = true;
                            break;
                        }
                    }
                }
                for (Player p : game.getCommittedToCrusadeRealms()) {
                    p.setCommittedToCrusade(false);
                    boolean hasUnitsThere = p.getSingularInfantry().contains(area)
                            || area.equalsIgnoreCase(p.getArmy1().getLocation())
                            || area.equalsIgnoreCase(p.getArmy3().getLocation())
                            || area.equalsIgnoreCase(p.getArmy2().getLocation());
                    if (hasUnitsThere && !anyMuslims) {
                        player.scorePrestige(
                                2,
                                "having units in the crusade area and there being no Muslim realms in control of any provinces there.");
                    } else {
                        player.scorePrestige(
                                -2,
                                "either not having units in the crusade area or there being Muslim realms in control of any provinces there.");
                    }
                }
            }
            game.setCrusadeTokenArea(null);
        }

        // TODO: Active Power Struggle resolution

    }

    private static void sendWildPowerChoices(Player player, boolean gain, int choiceCount) {
        if (choiceCount == 0) {
            return;
        }

        String action = gain ? "gain" : "lose";
        String label = gain ? "Gain" : "Lose";
        String prefix = gain ? "gain" : "lose";
        List<Button> buttons = List.of(
                Buttons.green(
                        prefix + "MonarchPower_admin",
                        label + " 1 Admin Power",
                        MiscEmojis.administrative_power.emojiString()),
                Buttons.blue(
                        prefix + "MonarchPower_diplo",
                        label + " 1 Diplo Power",
                        MiscEmojis.diplomatic_power.emojiString()),
                Buttons.red(
                        prefix + "MonarchPower_military",
                        label + " 1 Military Power",
                        MiscEmojis.military_power.emojiString()));

        for (int i = 0; i < choiceCount; i++) {
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " use buttons to " + action + " 1 monarch power of your choice.",
                    buttons);
        }
    }

    @ButtonHandler("gainMonarchPower_")
    public static void gainMonarchPower(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String type = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        player.adjustMonarchPower(type, 1, "choosing a Monarch Power gain");
        markMonarchPowerChoiceComplete(game, player);
        checkIfDoneGainingMonarchPower(game);
    }

    @ButtonHandler("loseMonarchPower_")
    public static void loseMonarchPower(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String type = buttonID.split("_")[1];
        Helper.deleteButtons(event);
        player.adjustMonarchPower(type, -1, "choosing a Monarch Power loss");
        markMonarchPowerChoiceComplete(game, player);
        checkIfDoneGainingMonarchPower(game);
    }

    private static void markMonarchPowerChoiceComplete(Game game, Player player) {
        boolean doneWaiting = game.decreaseWaitCount(player);
        if (doneWaiting) {
            game.setStoredValue(
                    "doneGainingMonarchPower",
                    game.getStoredValue("doneGainingMonarchPower") + "_" + player.getRealm());
        }
    }

    public static void checkIfDoneGainingMonarchPower(Game game) {
        for (Player p2 : game.getNotBotPlayers()) {
            if (!game.getStoredValue("doneGainingMonarchPower").contains(p2.getRealm())) {
                return;
            }
        }
        CleanupService.cleanup(game);
    }

    public static int getIncome(Game game, Player player) {
        int income = Helper.getBaseTaxOfRealm(game, player.getRealm());
        if (player.getIdeas().contains("ADM-Bureaucracy")) {
            int ideaMoney = 2 + income / 10;
            income += ideaMoney;
        }
        income += (player.getVassalProvinces().size() + 1) / 2; // TODO: remove occupied ones;
        if (player.getStability() > 0) {
            income += 2;
        }
        if (game.getEmperorer().equalsIgnoreCase(player.getRealm())) {
            income += game.getImperialAuthority();
        }

        return income;
    }

    public static int getCosts(Game game, Player player) {
        int costs = 0;
        if (player.getStability() < 0) {
            costs += 2;
        }
        int pcDiscount = 0;
        if (game.getPapalController() == player) {
            pcDiscount = 1;
        }
        Map<String, CharacterModel> characters = Mapper.getCharacters();
        costs += getAdvisorCost(characters, player.getDiploAdvisor(), pcDiscount);
        costs += getAdvisorCost(characters, player.getMilitaryAdvisor(), pcDiscount);
        costs += getAdvisorCost(characters, player.getAdminAdvisor(), pcDiscount);
        costs += player.getLoans();
        costs += getArmyCost(player.getArmy1());
        costs += getArmyCost(player.getArmy2());
        costs += getArmyCost(player.getArmy3());
        costs += getShipsCosts(player);

        return costs;
    }

    private static int getAdvisorCost(Map<String, CharacterModel> characters, String advisorId, int discount) {
        CharacterModel advisor = characters.get(advisorId);
        return advisor == null ? 0 : advisor.getCost() - discount;
    }

    private static int getArmyCost(Army army) {
        int cost = 0;
        if (army == null) {
            return 0;
        }
        cost += army.getInfantry();
        cost += army.getArtillery();
        cost += army.getCavalry();
        cost += army.getMercenaryInfantry() * 2;
        cost += army.getMercenaryArtillery() * 2;
        cost += army.getMercenaryCavalry() * 2;

        return cost;
    }

    private static int getShipsCosts(Player player) {
        int cost = 0;
        for (String loc : player.getLightShips().keySet()) {
            int[] ships = player.getLightShips().get(loc);
            if (!Mapper.getProvinces().containsKey(loc)) {
                cost += ships[0];
            }
        }
        if (player.getFleet() != null) {
            if (player.getFleet().getLocation() != null
                    && !Mapper.getProvinces().containsKey(player.getFleet().getLocation())) {
                cost += player.getFleet().getGalleys();
                cost += player.getFleet().getLightShips();
                cost += player.getFleet().getHeavyShips();
            }
        }
        return cost;
    }
}
