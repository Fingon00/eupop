package ootie.service.cleanup;

import java.util.ArrayList;
import java.util.List;
import ootie.game.Army;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.service.action.administrative.ColonizeService;
import ootie.service.drawCardsPhase.DrawCardsPhaseService;
import ootie.service.finalscoring.FinalScoringService;

public class CleanupService {

    public static void cleanup(Game game) {

        for (Player player : game.getGamePlayers()) {
            disbandAllyUnits(player);
            reconcileManpower(player);
            repairShipsAndRefreshManpower(player);
            refreshMerchants(player);
            addColonistsToPool(player);
            player.setChangedNatFocus(false);
            player.setUsedEvent(false);
            if (player.isBot()) {
                player.setAlliances(new ArrayList<>());
            }
        }

        game.setDevastatedAreas(new ArrayList<>());
        // TODO: Reallocate imperial influence, roll for imperial authority if NPR emperor
        // TODO: More HRE stuff here
        boolean setAlready = false;
        for (String realm : game.getPassOrder()) {
            Player p = game.getPlayerByRealmOrColor(realm);
            if (!p.isFirstPlayer()) {
                if (!setAlready) {
                    p.setFirstPlayer(true);
                    MessageHelper.sendMessageToChannel(
                            game.getMainGameChannel(), p.getRepresentation() + " was made first player.");
                    setAlready = true;
                }
            } else {
                p.setFirstPlayer(false);
            }
        }
        game.setPassOrder(new ArrayList<>());
        // TODO: Force discard down to 5 ACs

        if (game.getEventDeckForCurrentAge().isEmpty()) {
            EndofAgeRoutineService.endOfAgeRoutine(game);
        } else {
            if (!hasAnyPlayerTriggeredEndgame(game)) {
                DrawCardsPhaseService.drawCardsPhase(game);
            } else {
                FinalScoringService.doFinalScoring(game);
            }
        }
    }

    public static boolean hasAnyPlayerTriggeredEndgame(Game game) {
        List<Player> players = game.getGamePlayers();
        for (Player player : players) {
            boolean isPrestigeLeader = player.getPrestige() >= 100 && players.size() > 1;
            for (Player opponent : players) {
                if (opponent != player && (long) player.getPrestige() - opponent.getPrestige() < 20) {
                    isPrestigeLeader = false;
                    break;
                }
            }
            if (isPrestigeLeader
                    || (player.getSmallProvinces().size() >= 20
                            && player.getLargeProvinces().size() >= 8
                            && player.getVassalProvinces().size() >= 19)) {
                return true;
            }
        }
        return false;
    }

    public static void disbandAllyUnits(Player player) {
        clearAllyUnits(player.getArmy1());
        clearAllyUnits(player.getArmy2());
        clearAllyUnits(player.getArmy3());
    }

    public static void clearAllyUnits(Army army) {
        army.setAlliedArtillery(0);
        army.setAlliedInfantry(0);
        army.setAlliedCavalry(0);
    }

    public static void reconcileManpower(Player player) {
        int usedManpower = getUsedManpower(player);
        int availM = getTotalManpowerFromOwnings(player);
        if (usedManpower < availM) {
            int diff = availM - usedManpower;
            player.setManpowerAvailable(player.getManpowerAvailable() + diff);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(), player.getRepresentation() + " gained " + diff + " manpower.");
        }
        if (availM < usedManpower) {
            int diff = usedManpower - availM;
            // TODO: Disband units buttons
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation() + " has a shortage of " + diff
                            + " manpower and must return that many units to the Supply.");
        }
    }

    public static int getArmyManpowerUsed(Army army) {
        return army.getArtillery() + army.getInfantry() + army.getCavalry();
    }

    public static int getUsedManpower(Player player) {
        return getArmyManpowerUsed(player.getArmy1())
                + player.getSingularInfantry().size()
                + player.getManpowerExhausted()
                + player.getManpowerAvailable()
                + getArmyManpowerUsed(player.getArmy2())
                + getArmyManpowerUsed(player.getArmy3());
    }

    public static int getTotalManpowerFromOwnings(Player player) {
        int totalM = 0;
        int counter = 0;
        for (String prov : player.getAllProvinces(false)) {
            if (player.getLargeProvinces().contains(prov)) {
                totalM++;
            } else {
                counter++;
                if (counter == 1) {
                    counter = -1;
                    totalM++;
                }
            }
        }
        counter = 0;
        for (String prov : player.getUnoccupiedVassalProvinces()) {
            counter++;
            if (counter == 1) {
                counter = -1;
                totalM++;
            }
        }

        return totalM;
    }

    public static void repairShipsAndRefreshManpower(Player player) {
        String loc = player.getFleet().getLocation();
        if (Mapper.getProvinces().get(loc) != null) {
            player.getFleet().setDamagedHeavyShips(0);
        }
        if (player.getManpowerExhausted() > 0) {
            int refreshed = Math.min((player.getManpowerExhausted() + 1) / 2, 6);
            refreshed = Math.max(refreshed, 3);
            refreshed = Math.min(refreshed, player.getManpowerExhausted());
            player.setManpowerExhausted(player.getManpowerExhausted() - refreshed);
            player.setManpowerAvailable(player.getManpowerAvailable() + refreshed);
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(), player.getRepresentation() + " refreshed " + refreshed + " manpower.");
        }
    }

    public static void refreshMerchants(Player player) {
        List<String> locations = new ArrayList<>();
        locations.addAll(player.getMerchants().keySet());
        for (String location : locations) {
            player.getMerchants().put(location, false);
        }
    }

    public static void addColonistsToPool(Player player) {
        int colonists = Math.min(
                4, ColonizeService.getColonialClaims(player, player.getGame()).size());
        player.setColonists(player.getColonists() + colonists);
        MessageHelper.sendMessageToChannel(
                player.getActionsChannel(), player.getRepresentation() + " gained " + colonists + " colonists.");
    }
}
