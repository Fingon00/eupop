package ootie.service.cleanup;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.ResourceHelper;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Army;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.ImageHelper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.ActionCardModel;
import ootie.service.action.administrative.ColonizeService;
import ootie.service.drawCardsPhase.DrawCardsPhaseService;
import ootie.service.finalscoring.FinalScoringService;
import ootie.service.image.FileUploadService;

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
        promptPlayersToDiscard(game);
    }

    public static void remainingCleanup(Game game) {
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

    private static void promptPlayersToDiscard(Game game) {
        boolean hasPlayerOverLimit = false;
        for (Player player : game.getGamePlayers()) {
            if (player.getActionCards().size() > 5) {
                promptPlayerToDiscard(game, player);
                hasPlayerOverLimit = true;
            }
        }
        if (!hasPlayerOverLimit) {
            remainingCleanup(game);
        }
    }

    private static void promptPlayerToDiscard(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        for (String actionCardId : player.getActionCards().stream().limit(24).toList()) {
            ActionCardModel actionCard = Mapper.getActionCards().get(actionCardId);
            if (actionCard == null) {
                throw new IllegalStateException("Unknown action card in hand: " + actionCardId);
            }
            buttons.add(Buttons.red(
                    player.getRealmCheckerPrefix() + "cleanupDiscardActionCard~" + actionCardId,
                    actionCard.getNameRepresentation()));
        }
        ThreadChannel cardsInfoThread = player.getCardsInfoThread();
        if (cardsInfoThread == null) {
            throw new IllegalStateException("Could not find or create Cards Info thread for " + player.getRealm());
        }
        MessageHelper.sendMessageToChannel(
                cardsInfoThread,
                player.getRepresentation(true) + " must discard down to 5 Action Cards. Choose one to discard.",
                buttons);
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(),
                player.getRepresentation(false)
                        + " must discard down to 5 Action Cards. They have been prompted to do so in their cards info.",
                buttons);
    }

    @ButtonHandler("cleanupDiscardActionCard~")
    public static void discardActionCard(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String actionCardId = buttonID.substring("cleanupDiscardActionCard~".length());
        ActionCardModel actionCard = Mapper.getActionCards().get(actionCardId);
        if (actionCard == null) {
            throw new IllegalArgumentException("Unknown Action Card: " + actionCardId);
        }
        String imagePath = ResourceHelper.getInstance().getCharacterFile(actionCardId);
        if (imagePath == null) {
            throw new IllegalStateException("Could not find image for Action Card: " + actionCardId);
        }
        BufferedImage cardImage = ImageHelper.read(imagePath);
        if (cardImage == null) {
            throw new IllegalStateException("Could not load image for Action Card: " + actionCardId);
        }
        var imageUpload = FileUploadService.createFileUpload(cardImage, actionCardId);
        if (imageUpload == null) {
            throw new IllegalStateException("Could not create image upload for Action Card: " + actionCardId);
        }

        boolean stillOverLimit;
        boolean allPlayersWithinLimit = false;
        discardActionCard(game, player, actionCardId);
        MessageHelper.sendMessageWithFile(
                game.getActionsChannel(),
                imageUpload.setDescription(actionCard.getName()),
                player.getRepresentation(false) + " discarded " + actionCard.getNameRepresentation() + ".",
                false,
                false);
        stillOverLimit = player.getActionCards().size() > 5;
        allPlayersWithinLimit = !stillOverLimit
                && game.getGamePlayers().stream()
                        .noneMatch(gamePlayer -> gamePlayer.getActionCards().size() > 5);
        Helper.deleteButtons(event);
        if (stillOverLimit) {
            promptPlayerToDiscard(game, player);
        } else if (allPlayersWithinLimit) {
            remainingCleanup(game);
        }
    }

    static void discardActionCard(Game game, Player player, String actionCardId) {
        ActionCardModel actionCard = Mapper.getActionCards().get(actionCardId);
        if (actionCard == null) {
            throw new IllegalArgumentException("Unknown Action Card: " + actionCardId);
        }
        List<String> discardPile =
                switch (actionCard.getType().toLowerCase(Locale.ROOT)) {
                    case "admin", "administrative" -> game.getAdministrativeActionCardDeckDiscard();
                    case "diplo", "diplomatic" -> game.getDiplomaticActionCardDeckDiscard();
                    case "military" -> game.getMilitaryActionCardDeckDiscard();
                    default -> throw new IllegalStateException("Invalid Action Card type: " + actionCard.getType());
                };
        if (!player.getActionCards().remove(actionCardId)) {
            throw new IllegalStateException("Action Card is not in " + player.getRealm() + "'s hand: " + actionCardId);
        }
        discardPile.add(actionCardId);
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
