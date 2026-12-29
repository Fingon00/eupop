package ootie.service.drawCardsPhase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.helpers.PlayerHelper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.ActionCardModel;
import ootie.model.MissionModel;
import ootie.service.turn.TurnStartService;

public class DrawCardsPhaseService {

    private static final String PHASE_STAGE_KEY = "drawCardsPhaseStage";
    private static final String MISSION_STAGE_KEY = "drawCardsMissionStage";
    private static final String MISSION_STAGE = "choosingMissions";
    private static final String MISSION_MENU_PREFIX = "drawCardsMissionPick~";
    private static final String DRAW_STAGE = "drawingActionCards";
    private static final String PAYMENT_STAGE = "payingForActionCards";
    private static final int CARDS_TO_DRAW = 3;
    private static final int COST_PER_CARD = 2;

    public static void drawCardsPhase(Game game) {
        revealEvents(game);
        startActionCardDraws(game);
    }

    public static void pickReplaceMissions(Game game) {
        game.setStoredValue(MISSION_STAGE_KEY, MISSION_STAGE);
        for (Player player : game.getGamePlayers()) {
            player.setResolvedMissionChoicesThisPhase(player.isBot());
            player.setMissionToReplaceThisPhase(null);
        }
        for (Player player : game.getGamePlayers()) {
            if (!player.isBot()) {
                promptPlayerForMissionChoices(player);
            }
        }
        finishMissionSelectionIfReady(game);
    }

    public static void revealEvents(Game game) {
        int eventsToSetAside = game.getGamePlayers().size() + 1;
        List<String> slice = game.getEventDeckForCurrentAge()
                .subList(
                        0,
                        Math.min(
                                eventsToSetAside,
                                game.getEventDeckForCurrentAge().size()));
        game.getUnrevealedEventCards().addAll(slice);
        slice.clear();

        int eventsToReveal = 3;
        List<String> slice2 = game.getUnrevealedEventCards()
                .subList(
                        0,
                        Math.min(eventsToReveal, game.getUnrevealedEventCards().size()));
        game.getRevealedEventCards().addAll(slice2);
        slice2.clear();
    }

    private static void startActionCardDraws(Game game) {
        for (Player player : game.getGamePlayers()) {
            player.getActionCardsDrawnThisPhase().clear();
            player.setResolvedActionCardsThisPhase(false);
        }
        game.setStoredValue(PHASE_STAGE_KEY, DRAW_STAGE);
        promptNextPlayerToDraw(game);
    }

    private static void promptNextPlayerToDraw(Game game) {
        Player player = getNextPlayerToDraw(game);
        if (player == null) {
            game.setStoredValue(PHASE_STAGE_KEY, PAYMENT_STAGE);
            MessageHelper.sendMessageToChannel(
                    game.getActionsChannel(),
                    "Action Card draws are complete. Players will now choose which cards to keep for 2 ducats each.");
            promptNextPlayerToPay(game);
            return;
        }

        List<Button> buttons = new ArrayList<>();
        addDrawButtonIfAvailable(game, player, buttons, "administrative", "Administrative");
        addDrawButtonIfAvailable(game, player, buttons, "diplomatic", "Diplomatic");
        addDrawButtonIfAvailable(game, player, buttons, "military", "Military");
        if (buttons.isEmpty()) {
            throw new IllegalStateException("No Action Cards are available for " + player.getRealm() + " to draw.");
        }
        sendToCardsInfoThread(
                player,
                player.getRepresentation(true) + " draw an Action Card. Choose a deck. "
                        + (CARDS_TO_DRAW - player.getActionCardsDrawnThisPhase().size())
                        + " draw(s) remaining.",
                buttons);
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(),
                player.getRepresentation() + " is choosing an Action Card. Draw buttons have been sent to "
                        + player.getRepresentation(false) + "'s Cards Info thread.");
    }

    private static void addDrawButtonIfAvailable(
            Game game, Player player, List<Button> buttons, String type, String label) {
        if (hasAvailableCards(game, type)) {
            buttons.add(Buttons.green(player.getRealmCheckerPrefix() + "drawCardsDraw~" + type, label));
        }
    }

    @ButtonHandler("drawCardsDraw~")
    public static void drawActionCard(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        if (!DRAW_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))
                || player.isBot()
                || getNextPlayerToDraw(game) != player) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "It is not your turn to draw Action Cards.");
            return;
        }

        String type = buttonID.substring("drawCardsDraw~".length()).toLowerCase(Locale.ROOT);
        if (!hasAvailableCards(game, type)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That Action Card deck is empty.");
            return;
        }

        game.drawActionCard(player, type);
        String actionCardId = player.getActionCards().getLast();
        player.getActionCardsDrawnThisPhase().add(actionCardId);
        Helper.deleteButtons(event);
        PlayerHelper.showActionCards(player);
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(),
                player.getRepresentation() + " drew a " + getDeckLabel(type) + " Action Card.");
        promptNextPlayerToDraw(game);
    }

    private static Player getNextPlayerToDraw(Game game) {
        for (Player player : getPlayersInTurnOrder(game)) {
            if (!player.isBot() && player.getActionCardsDrawnThisPhase().size() < CARDS_TO_DRAW) {
                return player;
            }
        }
        return null;
    }

    private static boolean hasAvailableCards(Game game, String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "administrative" ->
                !game.getAdministrativeActionCardDeck().isEmpty()
                        || !game.getAdministrativeActionCardDeckDiscard().isEmpty();
            case "diplomatic" ->
                !game.getDiplomaticActionCardDeck().isEmpty()
                        || !game.getDiplomaticActionCardDeckDiscard().isEmpty();
            case "military" ->
                !game.getMilitaryActionCardDeck().isEmpty()
                        || !game.getMilitaryActionCardDeckDiscard().isEmpty();
            default -> false;
        };
    }

    private static void promptNextPlayerToPay(Game game) {
        Player player = getNextPlayerToPay(game);
        if (player == null) {
            finishActionCardPayments(game);
            return;
        }
        promptPlayerToPay(player);
    }

    private static Player getNextPlayerToPay(Game game) {
        for (Player player : getPlayersInTurnOrder(game)) {
            if (!player.isBot() && !player.isResolvedActionCardsThisPhase()) {
                return player;
            }
        }
        return null;
    }

    private static void promptPlayerToPay(Player player) {
        List<String> drawnCards = player.getActionCardsDrawnThisPhase();
        if (drawnCards.isEmpty()) {
            player.setResolvedActionCardsThisPhase(true);
            promptNextPlayerToPay(player.getGame());
            return;
        }

        List<Button> buttons = new ArrayList<>();
        if (player.getDucats() >= COST_PER_CARD) {
            for (String actionCardId : drawnCards) {
                ActionCardModel card = Mapper.getActionCards().get(actionCardId);
                if (card == null) {
                    throw new IllegalStateException("Unknown Action Card: " + actionCardId);
                }
                buttons.add(Buttons.green(
                        player.getRealmCheckerPrefix() + "drawCardsKeep~" + actionCardId,
                        "Keep " + card.getName() + " (" + COST_PER_CARD + " ducats)"));
            }
        }
        buttons.add(Buttons.red(player.getRealmCheckerPrefix() + "drawCardsDiscardAll", "Discard remaining cards"));
        sendToCardsInfoThread(
                player,
                player.getRepresentation(true) + " may pay " + COST_PER_CARD
                        + " ducats for each drawn card to keep it. Any remaining cards will be discarded.",
                buttons);
        MessageHelper.sendMessageToChannel(
                player.getGame().getActionsChannel(),
                player.getRepresentation() + " is choosing which drawn Action Cards to keep. "
                        + "Choice buttons have been sent to " + player.getRepresentation(false)
                        + "'s Cards Info thread.");
    }

    @ButtonHandler("drawCardsKeep~")
    public static void keepDrawnActionCard(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        if (!PAYMENT_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))
                || player.isBot()
                || getNextPlayerToPay(game) != player) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "It is not your turn to choose Action Cards.");
            return;
        }

        String actionCardId = buttonID.substring("drawCardsKeep~".length());
        try {
            keepActionCard(player, actionCardId);
        } catch (IllegalArgumentException e) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, e.getMessage());
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(), player.getRepresentation() + " paid 2 ducats to keep an Action Card.");
        if (player.getActionCardsDrawnThisPhase().isEmpty()) {
            player.setResolvedActionCardsThisPhase(true);
            promptNextPlayerToPay(game);
        } else {
            promptPlayerToPay(player);
        }
    }

    static void keepActionCard(Player player, String actionCardId) {
        if (!player.getActionCardsDrawnThisPhase().contains(actionCardId)
                || !player.getActionCards().contains(actionCardId)) {
            throw new IllegalArgumentException("That card is not awaiting a keep-or-discard choice.");
        }
        if (player.getDucats() < COST_PER_CARD) {
            throw new IllegalArgumentException("You do not have enough ducats to keep this Action Card.");
        }
        player.getActionCardsDrawnThisPhase().remove(actionCardId);
        player.setDucats(player.getDucats() - COST_PER_CARD);
    }

    @ButtonHandler("drawCardsDiscardAll")
    public static void discardUnpaidCards(Game game, Player player, ButtonInteractionEvent event) {
        if (!PAYMENT_STAGE.equals(game.getStoredValue(PHASE_STAGE_KEY))
                || player.isBot()
                || getNextPlayerToPay(game) != player) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "It is not your turn to choose Action Cards.");
            return;
        }

        List<String> cardsToDiscard = new ArrayList<>(player.getActionCardsDrawnThisPhase());
        for (String actionCardId : cardsToDiscard) {
            ActionCardModel actionCard = discardUnpaidActionCard(game, player, actionCardId);
            PlayerHelper.announceActionCardDiscard(game, player, actionCard.getId());
        }
        player.getActionCardsDrawnThisPhase().clear();
        player.setResolvedActionCardsThisPhase(true);
        Helper.deleteButtons(event);
        if (player.getActionCards().isEmpty()) {
            sendToCardsInfoThread(player, "You have no Action Cards in your hand.", List.of());
        } else {
            PlayerHelper.showActionCards(player);
        }
        promptNextPlayerToPay(game);
    }

    static ActionCardModel discardUnpaidActionCard(Game game, Player player, String actionCardId) {
        if (!player.getActionCardsDrawnThisPhase().contains(actionCardId)) {
            throw new IllegalArgumentException("That card is not awaiting a keep-or-discard choice.");
        }
        ActionCardModel actionCard = Mapper.getActionCards().get(actionCardId);
        if (actionCard == null) {
            throw new IllegalStateException("Unknown Action Card: " + actionCardId);
        }
        if (!player.getActionCards().remove(actionCardId)) {
            throw new IllegalStateException("Action Card is not in " + player.getRealm() + "'s hand: " + actionCardId);
        }
        getDiscardPile(game, actionCard).add(actionCardId);
        player.getActionCardsDrawnThisPhase().remove(actionCardId);
        return actionCard;
    }

    private static List<String> getDiscardPile(Game game, ActionCardModel actionCard) {
        return switch (actionCard.getType().toLowerCase(Locale.ROOT)) {
            case "administrative" -> game.getAdministrativeActionCardDeckDiscard();
            case "diplomatic" -> game.getDiplomaticActionCardDeckDiscard();
            case "military" -> game.getMilitaryActionCardDeckDiscard();
            default -> throw new IllegalStateException("Invalid Action Card type: " + actionCard.getType());
        };
    }

    private static void finishActionCardPayments(Game game) {
        for (Player player : game.getGamePlayers()) {
            player.getActionCardsDrawnThisPhase().clear();
            player.setResolvedActionCardsThisPhase(false);
        }
        game.setStoredValue(PHASE_STAGE_KEY, "");
        MessageHelper.sendMessageToChannel(
                game.getActionsChannel(), "All players have resolved their drawn Action Cards.");
        pickReplaceMissions(game);
    }

    private static void promptPlayerForMissionChoices(Player player) {
        if (getAvailableMissions(player).isEmpty()) {
            player.setResolvedMissionChoicesThisPhase(true);
            return;
        }

        List<Button> buttons = new ArrayList<>();
        if (player.getMissions().size() < 2) {
            buttons.add(Buttons.green(player.getRealmCheckerPrefix() + "drawCardsMissionAdd", "Pick a new Mission"));
        }
        for (String missionId : player.getMissions()) {
            MissionModel mission = getMission(missionId);
            buttons.add(Buttons.green(
                    player.getRealmCheckerPrefix() + "drawCardsMissionReplace~" + missionId,
                    "Replace " + getMissionDisplayName(mission)));
        }
        buttons.add(Buttons.gray(player.getRealmCheckerPrefix() + "drawCardsMissionDone", "Done"));
        sendToCardsInfoThread(
                player, "You may pick Missions until you have 2, replace any held Mission, or finish.", buttons);
    }

    @ButtonHandler("drawCardsMissionAdd")
    public static void beginAddingMission(Game game, Player player, ButtonInteractionEvent event) {
        if (!isMissionChoiceActive(game, player)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You cannot choose Missions right now.");
            return;
        }
        if (player.getMissions().size() >= 2) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You already have 2 Missions.");
            return;
        }
        if (getAvailableMissions(player).isEmpty()) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You have no eligible Missions to choose.");
            return;
        }

        player.setMissionToReplaceThisPhase(null);
        Helper.deleteButtons(event);
        sendMissionSelectionMenu(player, "add");
    }

    @ButtonHandler("drawCardsMissionReplace~")
    public static void beginReplacingMission(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        if (!isMissionChoiceActive(game, player)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You cannot choose Missions right now.");
            return;
        }
        String oldMissionId = buttonID.substring("drawCardsMissionReplace~".length());
        if (!player.getMissions().contains(oldMissionId)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That Mission is no longer in your hand.");
            return;
        }
        if (getAvailableMissions(player).isEmpty()) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You have no eligible Missions to choose.");
            return;
        }

        player.setMissionToReplaceThisPhase(oldMissionId);
        Helper.deleteButtons(event);
        sendMissionSelectionMenu(player, "replace");
    }

    @ButtonHandler("drawCardsMissionDone")
    public static void finishChoosingMissions(Game game, Player player, ButtonInteractionEvent event) {
        if (!isMissionChoiceActive(game, player)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You cannot choose Missions right now.");
            return;
        }
        player.setMissionToReplaceThisPhase(null);
        Helper.deleteButtons(event);
        resolveMissionChoices(game, player);
    }

    @ButtonHandler("drawCardsMissionBack")
    public static void returnToMissionChoices(Game game, Player player, ButtonInteractionEvent event) {
        if (!isMissionChoiceActive(game, player)) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "You cannot choose Missions right now.");
            return;
        }
        player.setMissionToReplaceThisPhase(null);
        Helper.deleteButtons(event);
        promptPlayerForMissionChoices(player);
    }

    @ButtonHandler("drawCardsMissionPick~")
    public static void selectMission(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String selectedMissionId = buttonID.substring("drawCardsMissionPick~".length());
        String error = null;
        synchronized (game) {
            if (!isMissionChoiceActive(game, player)) {
                error = "You cannot choose Missions right now.";
            } else if (selectedMissionId.isEmpty()) {
                error = "That Mission choice is invalid.";
            } else {
                boolean missionAvailable = getAvailableMissions(player).stream()
                        .anyMatch(mission -> mission.getId().equals(selectedMissionId));
                if (!missionAvailable) {
                    error = "That Mission is no longer available.";
                } else if (player.getMissionToReplaceThisPhase() == null) {
                    if (player.getMissions().size() >= 2) {
                        error = "You already have 2 Missions.";
                    } else {
                        takeMission(player, selectedMissionId);
                    }
                } else {
                    String oldMissionId = player.getMissionToReplaceThisPhase();
                    if (!player.getMissions().contains(oldMissionId)) {
                        error = "That Mission is no longer in your hand.";
                    } else {
                        replaceMission(player, oldMissionId, selectedMissionId);
                    }
                }
                if (error == null) {
                    player.setMissionToReplaceThisPhase(null);
                }
            }
        }

        if (error != null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, error);
            return;
        }

        Helper.deleteButtons(event);
        PlayerHelper.showMissions(player);
        promptPlayerForMissionChoices(player);
        finishMissionSelectionIfReady(game);
    }

    private static void sendMissionSelectionMenu(Player player, String action) {
        List<MissionModel> availableMissions = getAvailableMissions(player);
        if (availableMissions.size() > 24) {
            throw new IllegalStateException("Mission picker has " + availableMissions.size()
                    + " options; one button row must be reserved for Back.");
        }

        List<Button> buttons = new ArrayList<>();
        for (MissionModel mission : availableMissions) {
            buttons.add(Buttons.green(
                    player.getRealmCheckerPrefix() + MISSION_MENU_PREFIX + mission.getId(),
                    "Choose " + getMissionDisplayName(mission)));
        }
        buttons.add(Buttons.gray(player.getRealmCheckerPrefix() + "drawCardsMissionBack", "Back"));
        String prompt = "Choose a Mission" + ("replace".equals(action) ? " to replace your current Mission." : ".");
        sendToCardsInfoThread(player, prompt, buttons);
    }

    static List<MissionModel> getAvailableMissions(Player player) {
        Map<String, MissionModel> missionsById = Mapper.getMissions();
        Set<String> heldMissionIds = new LinkedHashSet<>(player.getMissions());
        Set<String> completedMissionIdentifiers = new LinkedHashSet<>();
        for (String completedMissionId : player.getCompletedMissions()) {
            completedMissionIdentifiers.add(completedMissionId);
            MissionModel completedMission = missionsById.get(completedMissionId);
            if (completedMission != null) {
                completedMissionIdentifiers.add(completedMission.getCode());
            }
        }

        List<MissionModel> available = new ArrayList<>();
        for (String missionId : new LinkedHashSet<>(player.getUnusedMissions())) {
            if (heldMissionIds.contains(missionId)) {
                continue;
            }
            MissionModel mission = missionsById.get(missionId);
            if (mission == null) {
                throw new IllegalStateException("Unknown Mission in unusedMissions: " + missionId);
            }
            List<String> prerequisites = mission.getPrerequisiteMissions();
            if (prerequisites == null
                    || prerequisites.isEmpty()
                    || prerequisites.stream().anyMatch(completedMissionIdentifiers::contains)) {
                available.add(mission);
            }
        }
        return available;
    }

    static void takeMission(Player player, String missionId) {
        if (player.getMissions().size() >= 2) {
            throw new IllegalArgumentException("You already have 2 Missions.");
        }
        if (!player.getUnusedMissions().remove(missionId)) {
            throw new IllegalArgumentException("That Mission is not in your unusedMissions deck.");
        }
        player.getMissions().add(missionId);
    }

    static void replaceMission(Player player, String oldMissionId, String newMissionId) {
        int oldMissionIndex = player.getMissions().indexOf(oldMissionId);
        if (oldMissionIndex < 0) {
            throw new IllegalArgumentException("That Mission is no longer in your hand.");
        }
        if (!player.getUnusedMissions().remove(newMissionId)) {
            throw new IllegalArgumentException("That replacement Mission is not in your unusedMissions deck.");
        }
        player.getMissions().set(oldMissionIndex, newMissionId);
        player.getUnusedMissions().add(oldMissionId);
    }

    private static boolean isMissionChoiceActive(Game game, Player player) {
        return MISSION_STAGE.equals(game.getStoredValue(MISSION_STAGE_KEY))
                && !player.isBot()
                && !player.isResolvedMissionChoicesThisPhase();
    }

    private static void resolveMissionChoices(Game game, Player player) {
        synchronized (game) {
            if (!isMissionChoiceActive(game, player)) {
                return;
            }
            player.setResolvedMissionChoicesThisPhase(true);
        }
        finishMissionSelectionIfReady(game);
    }

    private static void finishMissionSelectionIfReady(Game game) {
        synchronized (game) {
            if (!MISSION_STAGE.equals(game.getStoredValue(MISSION_STAGE_KEY))) {
                return;
            }
            boolean allResolved =
                    game.getGamePlayers().stream().allMatch(p -> p.isBot() || p.isResolvedMissionChoicesThisPhase());
            if (!allResolved) {
                return;
            }
            game.setStoredValue(MISSION_STAGE_KEY, "");
        }

        MessageHelper.sendMessageToChannel(game.getActionsChannel(), "All players have resolved their Missions.");
        List<Player> playersInTurnOrder = getPlayersInTurnOrder(game);
        if (playersInTurnOrder.isEmpty()) {
            throw new IllegalStateException("Cannot start the first turn because the game has no players.");
        }
        TurnStartService.startTurn(playersInTurnOrder.getFirst(), game);
    }

    private static MissionModel getMission(String missionId) {
        MissionModel mission = Mapper.getMissions().get(missionId);
        if (mission == null) {
            throw new IllegalStateException("Unknown Mission: " + missionId);
        }
        return mission;
    }

    private static String getMissionDisplayName(MissionModel mission) {
        String label = mission.getCode() + ": " + mission.getName();
        return label.length() > 70 ? label.substring(0, 70) : label;
    }

    private static void sendToCardsInfoThread(Player player, String message, List<Button> buttons) {
        ThreadChannel cardsInfoThread = player.getCardsInfoThread();
        if (cardsInfoThread == null) {
            throw new IllegalStateException("Could not find or create Cards Info thread for " + player.getRealm());
        }
        MessageHelper.sendMessageToChannel(cardsInfoThread, message, buttons);
    }

    private static String getDeckLabel(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "administrative" -> "Administrative";
            case "diplomatic" -> "Diplomatic";
            case "military" -> "Military";
            default -> throw new IllegalArgumentException("Unknown Action Card type: " + type);
        };
    }

    private static List<Player> getPlayersInTurnOrder(Game game) {
        List<Player> players = new ArrayList<>();
        for (String realm : game.getPlayerOrder()) {
            Player player = game.getPlayerByRealmOrColor(realm);
            if (player != null && !players.contains(player)) {
                players.add(player);
            }
        }
        for (Player player : game.getGamePlayers()) {
            if (!players.contains(player)) {
                players.add(player);
            }
        }
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).isFirstPlayer()) {
                Collections.rotate(players, -i);
                break;
            }
        }
        return players;
    }
}
