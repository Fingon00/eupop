package ootie.service.peaceNrebels;

import java.util.ArrayList;
import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.RealmModel;

public class PeaceNRebelsService {

    public static void peaceNRebels(Game game) {
        removeCBandTruces(game);
        nprInvasions(game);
    }

    public static void removeCBandTruces(Game game) {
        for (Player player : game.getGamePlayers()) {
            player.setTruces(new ArrayList<>());
            for (String realm : player.getCasusBelli()) {
                if (!player.getAtWarWith().contains(realm)) {
                    player.scorePrestige(-3, "not being at war with " + realm + " despite having a CB with them.");
                }
            }
            player.setCasusBelli(new ArrayList<>());
        }
    }

    public static void nprInvasions(Game game) {}

    public static boolean isOnlyAllyOrCapitalVassalWithMostInfluence(Game game, Player player, String realm) {
        if (game == null || player == null || realm == null || realm.isBlank()) {
            return false;
        }

        Player targetPlayer = game.getPlayerByRealmOrColor(realm);
        String realmName = targetPlayer == null ? realm : targetPlayer.getRealm();

        boolean isOnlyAlly =
                player.getAlliances().stream().anyMatch(alliedRealm -> alliedRealm.equalsIgnoreCase(realmName))
                        && game.getGamePlayers().stream()
                                .filter(otherPlayer -> otherPlayer != player)
                                .noneMatch(otherPlayer -> otherPlayer.getAlliances().stream()
                                        .anyMatch(alliedRealm -> alliedRealm.equalsIgnoreCase(realmName)));
        boolean noOtherRealmsAreAllies = game.getGamePlayers().stream()
                .filter(otherPlayer -> otherPlayer != player)
                .noneMatch(otherPlayer -> otherPlayer.getAlliances().stream()
                        .anyMatch(alliedRealm -> alliedRealm.equalsIgnoreCase(realmName)));
        if (!noOtherRealmsAreAllies) {
            return false;
        }

        RealmModel realmModel = Mapper.getRealms().values().stream()
                .filter(model -> model.getId().equalsIgnoreCase(realmName))
                .findFirst()
                .orElse(null);
        String capital = targetPlayer == null ? null : targetPlayer.getCapital();
        if (capital == null && realmModel != null) {
            capital = realmModel.getCapital();
        }
        String realmCapital = capital;
        boolean hasCapitalAsVassal = realmCapital != null
                && player.getVassalProvinces().stream().anyMatch(province -> province.equalsIgnoreCase(realmCapital));

        if (!isOnlyAlly && !hasCapitalAsVassal) {
            return false;
        }
        if (targetPlayer != null) {
            return true;
        }
        if (realmModel == null) {
            return false;
        }

        List<String> realmAreas = Helper.getAreasInRealm(game, realmName);
        if (realmAreas.isEmpty()
                || realmAreas.stream()
                        .anyMatch(area -> game.getInfluenceInArea(area).stream()
                                        .filter(color -> color.equalsIgnoreCase(player.getColor()))
                                        .count()
                                < 2)) {
            return false;
        }

        int playerInfluence = Helper.getAllInfluenceInNPRAreas(game, realmName, player);
        if (playerInfluence < 2) {
            return false;
        }
        return game.getGamePlayers().stream()
                .filter(otherPlayer -> otherPlayer != player)
                .allMatch(otherPlayer ->
                        playerInfluence > Helper.getAllInfluenceInNPRAreas(game, realmName, otherPlayer));
    }

    public static void rebelsSiegeOrMove(Game game) {}

    public static void peaceResolutions(Game game) {}

    public static void prestigePenalties(Game game) {
        for (Player player : game.getGamePlayers()) {
            for (String realm : player.getDisputedSuccessions()) {
                if (!isOnlyAllyOrCapitalVassalWithMostInfluence(game, player, realm)) {
                    player.scorePrestige(-3, "disputed succession with " + realm + ".");
                }
            }
            player.setDisputedSuccessions(new ArrayList<>());

            int occupiedProvincePenalty = 0;
            for (String province : player.getLargeProvinces()) {
                if (isEnemyOccupiedOrRebel(game, player, province)) {
                    occupiedProvincePenalty += 2;
                }
            }
            for (String province : player.getSmallProvinces()) {
                if (isEnemyOccupiedOrRebel(game, player, province)) {
                    occupiedProvincePenalty++;
                }
            }

            occupiedProvincePenalty = Math.min(5, occupiedProvincePenalty);
            if (occupiedProvincePenalty > 0) {
                player.scorePrestige(-occupiedProvincePenalty, "having provinces occupied by enemies or rebels.");
            }
        }
        interregnum(game);
    }

    private static boolean isEnemyOccupiedOrRebel(Game game, Player player, String province) {
        return game.getRebelOccupiedProvinces().contains(province)
                || game.getGamePlayers().stream()
                        .filter(occupier -> occupier != player)
                        .anyMatch(occupier -> occupier.getOccupiedProvinces().contains(province));
    }

    public static void interregnum(Game game) {
        for (Player player : game.getGamePlayers()) {
            if (player.getRuler() == null
                    || player.getRuler().isEmpty()
                    || player.getRuler().equalsIgnoreCase("Aid-1")
                    || player.getRuler().equalsIgnoreCase("007-1")) {
                MessageHelper.sendMessageToChannel(
                        player.getActionsChannel(),
                        player.getRepresentation()
                                + " is suffering an interregnum and will lose 1 stability and have any royal marriages in their capital flipped to their disputed succession side.");
                player.loseStability();
                for (Player p2 : game.getGamePlayers()) {
                    if (p2 == player) {
                        continue;
                    }
                    if (p2.getRoyalMarriages().contains(player.getRealm())) {
                        p2.getDisputedSuccessions().add(player.getRealm());
                    }
                }
            }
        }
        religiousDissent(game);
    }

    public static void religiousDissent(Game game) {}

    public static void gainRemoveUnrest(Game game) {}

    public static void rollRebelDice(Game game) {}
}
