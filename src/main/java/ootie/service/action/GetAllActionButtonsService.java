package ootie.service.action;

import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.components.buttons.Button;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.message.MessageHelper;
import ootie.service.action.administrative.ColonizeService;
import ootie.service.action.administrative.ConvertAreaService;
import ootie.service.action.diplomatic.FabricateClaimsService;
import ootie.service.action.diplomatic.ForgeAllianceService;
import ootie.service.action.minor.ExcommunicationService;

public class GetAllActionButtonsService {

    public static List<Button> getAllActionsButtons(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        buttons.addAll(getGenericActions(game, player));
        buttons.addAll(getAdministrativeActions(game, player));
        buttons.addAll(getDiplomaticActions(game, player));
        buttons.addAll(getMilitaryActions(game, player));
        buttons.add(Buttons.gray("getMinorActions", "Do Minor Actions"));
        if (player.isUsedEvent()) {
            buttons.add(Buttons.gray(player.getRealmCheckerPrefix() + "passForRound", "Pass"));
        }
        return buttons;
    }

    @ButtonHandler("getMinorActions")
    public static void getMinorActions(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        if (player.getLoans() < 5) {
            buttons.add(Buttons.green("takeLoan", "Take Loan"));
        }
        int loanAmount = 6;
        if (player.getIdeas().contains("ADM-National-Bank")) {
            loanAmount = 9;
        }
        if (player.getLoans() > 0 && player.getDucats() >= loanAmount) {
            buttons.add(Buttons.blue("payLoan", "Pay Loan"));
        }
        if (player.getActionCards().size() > 0) {
            buttons.add(Buttons.blue("appointLeader", "Appoint Advisor/Leader"));
        }
        if (player.getMilitaryPower() > 0 && player.getManpowerExhausted() > 0) {
            buttons.add(Buttons.red("replenishManpower", "Replenish Manpower"));
        }
        buttons.add(Buttons.gray("deleteButtons", "Done"));
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(), "You can use these buttons to do minor actions", buttons);
    }

    public static List<Button> getMilitaryActions(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        if (player.getMilitaryPower() > 0) {
            buttons.add(Buttons.red("declareWarStart", "Declare War"));
            buttons.add(Buttons.red("activateUnitsStart", "Activate Units"));
            buttons.add(Buttons.red("recruitUnitsStart", "Recruit Units"));
            if (player.getUnrestProvinces().size() > 0) {
                buttons.add(Buttons.red("suppressUnrestStart", "Suppress Unrest"));
            }
        }
        return buttons;
    }

    public static List<Button> getDiplomaticActions(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        if (player.getDiploPower() > 0) {
            buttons.add(Buttons.blue("influenceStart", "Influence"));
            if (player.getAtWarWith().isEmpty()) {
                if (ForgeAllianceService.getRealmsPlayerCanAllyWith(player, game)
                                .size()
                        > 0) {
                    buttons.add(Buttons.blue("forgeAllianceStart", "Forge Alliance"));
                }
                if (player.getDiploPower() > 1
                        && FabricateClaimsService.getAreasPlayerCanClaim(player, game)
                                        .size()
                                > 0) {
                    buttons.add(Buttons.blue("fabricateClaimsStart", "Fabricate Claims"));
                }
            }
            boolean canTrade = true;
            if (canTrade) {
                buttons.add(Buttons.blue("tradeStart", "Trade"));
            }
        }
        return buttons;
    }

    public static List<Button> getAdministrativeActions(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();

        int bonus = 0;
        if (player == game.getPapalController()) {
            bonus++;
        }
        if ("Orthodox".equalsIgnoreCase(player.getStateReligion())
                && (player.getStability() < 1 && player.getStability() > -2)) {
            bonus++;
        }
        if (player.getIdeas().contains("ADM-Church-Attendance-Duty")) {
            bonus++;
        }
        int cost = 5 + player.getStability() - bonus;
        if (player.getAdminPower() >= cost) {
            buttons.add(Buttons.green("increaseStabilityStart", "Increase Stability (" + cost + " Admin Power)"));
        }
        bonus = 0;
        if (player.getIdeas().contains("ADM-Inquisition")) {
            bonus++;
        }
        if (player.getAdminPower() + bonus > 1
                && !ConvertAreaService.getAreasToConvert(player, game).isEmpty()) {
            buttons.add(Buttons.green("convertAreaStart", "Convert Area"));
        }
        bonus = 0;
        if (player.getIdeas().contains("ADM-Colonization-Policy")) {
            bonus++;
        }
        if (player.getColonists() + player.getAdminPower() + bonus > 3
                && ColonizeService.getColonialClaimsConnectedToCapital(player, game)
                                .size()
                        > 0) {
            buttons.add(Buttons.green("colonizeStart", "Colonize"));
        }

        return buttons;
    }

    public static List<Button> getGenericActions(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        if (!player.isUsedEvent()) {
            buttons.add(Buttons.gray("useEventStart", "Use Event"));
        }
        if (game.getNotBotPlayers().size() > 1) {
            buttons.add(Buttons.gray("ptpDiploStart", "Player to Player Diplomacy"));
        }
        if (player.getDiploPower() > 4 || player.getAdminPower() > 4 || player.getMilitaryPower() > 4) {
            buttons.add(Buttons.gray("researchIdeaStart", "Research Idea"));
        }
        buttons.add(Buttons.gray("changeStateReligionStart", "Change State Religion"));
        if (!player.isChangedNatFocus()) {
            buttons.add(Buttons.gray("changeNatFocusStart", "Change National Focus"));
        }
        boolean canExplore = true;
        if (player.getDiploPower() > 0 && player.getMilitaryPower() > 0 && canExplore) {
            buttons.add(Buttons.gray("exploreStart", "Explore"));
        }
        if (player.getActionCards().size() > 0) {
            buttons.add(Buttons.gray(
                    "acStart", "Play Action Card (" + player.getActionCards().size() + ")"));
        }
        if (player == game.getPapalController()
                && game.getCrusadeTokenArea() == null
                && ExcommunicationService.getEligibleTargets(game, player).size() > 0
                && player.getDiploPower() > 1) {
            buttons.add(Buttons.red("excommunicateStart", "Excommunicate"));
        }
        return buttons;
    }
}
