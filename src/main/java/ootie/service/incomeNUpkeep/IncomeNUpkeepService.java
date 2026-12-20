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
import ootie.model.CharacterModel;

public class IncomeNUpkeepService {

    public static void startPhase4(Game game) {
        List<Button> buttons = new ArrayList<>();
        buttons.add(Buttons.green("cutCosts", "Cut costs"));
        buttons.add(Buttons.blue("collectIncome", "Collect Income, Monarch Power, & Prestige"));
        String msg = game.getPing()
                + " use the buttons to cut costs and then collect income. The next phase will start once everyone has done this.";
    }

    @ButtonHandler("collectIncome")
    public static void collectIncome(Game game, Player player, ButtonInteractionEvent event) {
        int income = getIncome(game, player);
        int costs = getCosts(game, player);

        int netIncome = income - costs;
        if (player.getDucats() + netIncome < 0) {
            // TODO: Loan process and bankruptcy probs
        } else {
            player.setDucats(player.getDucats() + netIncome);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " took had " + costs + " ducats in costs and " + income
                            + " ducats in income, resulting in a net income of " + netIncome + " ducats ("
                            + (player.getDucats() - netIncome) + " -> " + player.getDucats() + ").");
        }

        if (player.getDucats() > 49) {
            // TODO: Corruption buttons
        } else {

        }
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
