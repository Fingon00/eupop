package ootie.service.cleanup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.buttons.Buttons;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.GameImageHelper;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.IdeaModel;
import ootie.model.MilestoneModel;
import ootie.model.Source.ComponentSource;
import ootie.service.drawCardsPhase.DrawCardsPhaseService;
import ootie.service.finalscoring.FinalScoringService;
import ootie.service.image.FileUploadService;

public class EndofAgeRoutineService {

    public static void endOfAgeRoutine(Game game) {
        if (game.getEventDeck().isEmpty()) {
            FinalScoringService.doFinalScoring(game);
        } else {
            game.setAge(game.getAge() + 1);
            prepareEventDeck(game);
            refreshMilestones(game);
            replaceUnresearchedIdeas(game);
            leastPrestigeAction(game);
        }
    }

    public static void leastPrestigeAction(Game game) {
        Player leastPrestige = getUniqueLeastPrestigePlayer(game);
        if (leastPrestige != null) {
            List<Button> buttons = getLeastPrestigeReplacementTargetButtons(game, leastPrestige);
            if (buttons.size() == 0) {
                MessageHelper.sendMessageToChannel(
                        leastPrestige.getActionsChannel(), "There are no eligible ideas or milestones to replace.");
                royalMarriageReturn(game);
                return;
            }
            buttons.add(Buttons.gray(leastPrestige.getRealmCheckerPrefix() + "leastPrestigeDecline", "Decline"));
            MessageHelper.sendMessageToChannel(
                    leastPrestige.getActionsChannel(),
                    leastPrestige.getRepresentation(true)
                            + " may replace one displayed idea or milestone. Choose one to replace, or decline.",
                    buttons);
        } else {
            royalMarriageReturn(game);
        }
    }

    static Player getUniqueLeastPrestigePlayer(Game game) {
        Player leastPrestige = null;
        int leastPrestigeValue = Integer.MAX_VALUE;
        boolean tiedForLeast = false;
        for (Player player : game.getGamePlayers()) {
            if (player.getPrestige() < leastPrestigeValue) {
                leastPrestigeValue = player.getPrestige();
                leastPrestige = player;
                tiedForLeast = false;
            } else if (player.getPrestige() == leastPrestigeValue) {
                tiedForLeast = true;
            }
        }
        if (tiedForLeast || leastPrestige == null || leastPrestige.isBot()) {
            return null;
        }
        return leastPrestige;
    }

    private static List<Button> getLeastPrestigeReplacementTargetButtons(Game game, Player player) {
        List<Button> buttons = new ArrayList<>();
        for (String milestoneId : getCurrentMilestones(game)) {
            MilestoneModel milestone = Mapper.getMilestones().get(milestoneId);
            if (milestone == null) {
                throw new IllegalStateException("Unknown displayed milestone: " + milestoneId);
            }
            if (!getEligibleMilestones(game.getAge(), milestone.getType(), milestoneId, game.isUsesDefyingDestiny())
                    .isEmpty()) {
                buttons.add(Buttons.green(
                        player.getRealmCheckerPrefix() + "leastPrestigeChoose~milestone~" + milestoneId,
                        "Milestone: " + milestoneId));
            }
        }

        for (String type : List.of("administrative", "diplomatic", "military")) {
            List<String> currentIdeas = getCurrentIdeasForType(game, type);
            for (String ideaId : currentIdeas) {
                IdeaModel idea = Mapper.getIdeas().get(ideaId);
                if (idea == null) {
                    throw new IllegalStateException("Unknown displayed idea: " + ideaId);
                }
                if (isReplaceableIdea(game, ideaId, idea)
                        && !getEligibleReplacementIdeas(game, type, new HashSet<>(currentIdeas))
                                .isEmpty()) {
                    buttons.add(Buttons.blue(
                            player.getRealmCheckerPrefix() + "leastPrestigeChoose~idea~" + ideaId,
                            "Idea: " + idea.getName()));
                }
            }
        }
        return buttons;
    }

    @ButtonHandler("leastPrestigeDecline")
    public static void declineLeastPrestigeReplacement(Game game, ButtonInteractionEvent event, Player player) {
        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(), player.getRepresentation() + " declined the replacement choice.");
        royalMarriageReturn(game);
    }

    @ButtonHandler("leastPrestigeChoose~")
    public static void chooseLeastPrestigeReplacement(Game game, ButtonInteractionEvent event, String buttonID) {
        String[] parts = buttonID.split("~", 3);
        if (parts.length != 3) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That replacement option is invalid.");
            return;
        }

        String type = parts[1];
        String oldId = parts[2];
        List<Button> buttons = new ArrayList<>();
        if ("idea".equals(type)) {
            IdeaModel idea = Mapper.getIdeas().get(oldId);
            List<String> currentIdeas = idea == null ? List.of() : getCurrentIdeasForType(game, idea.getType());
            if (idea == null || !currentIdeas.contains(oldId) || !isReplaceableIdea(game, oldId, idea)) {
                MessageHelper.sendEphemeralMessageToEventChannel(event, "That idea is no longer eligible.");
                return;
            }
            for (String replacementId :
                    getEligibleReplacementIdeas(game, idea.getType(), new HashSet<>(currentIdeas))) {
                IdeaModel replacement = Mapper.getIdeas().get(replacementId);
                buttons.add(Buttons.green(
                        "leastPrestigeReplace~idea~" + oldId + "~" + replacementId, "Idea: " + replacement.getName()));
            }
        } else if ("milestone".equals(type)) {
            MilestoneModel milestone = Mapper.getMilestones().get(oldId);
            if (milestone == null
                    || !getCurrentMilestonesForType(game, milestone.getType()).contains(oldId)) {
                MessageHelper.sendEphemeralMessageToEventChannel(event, "That milestone is no longer eligible.");
                return;
            }
            for (String replacementId :
                    getEligibleMilestones(game.getAge(), milestone.getType(), oldId, game.isUsesDefyingDestiny())) {
                buttons.add(Buttons.green(
                        "leastPrestigeReplace~milestone~" + oldId + "~" + replacementId,
                        "Milestone: " + replacementId));
            }
        } else {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That replacement option is invalid.");
            return;
        }

        if (buttons.isEmpty()) {
            MessageHelper.sendEphemeralMessageToEventChannel(
                    event, "There are no eligible replacements for that card.");
            return;
        }
        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(), "Choose a replacement from the matching deck.", buttons);
    }

    @ButtonHandler("leastPrestigeReplace~")
    public static void applyLeastPrestigeReplacement(Game game, ButtonInteractionEvent event, String buttonID) {
        String[] parts = buttonID.split("~", 4);
        if (parts.length != 4) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That replacement option is invalid.");
            return;
        }

        String type = parts[1];
        String oldId = parts[2];
        String replacementId = parts[3];
        if ("idea".equals(type)) {
            IdeaModel idea = Mapper.getIdeas().get(oldId);
            if (idea == null
                    || !getCurrentIdeasForType(game, idea.getType()).contains(oldId)
                    || !isReplaceableIdea(game, oldId, idea)
                    || !getEligibleReplacementIdeas(
                                    game, idea.getType(), new HashSet<>(getCurrentIdeasForType(game, idea.getType())))
                            .contains(replacementId)) {
                MessageHelper.sendEphemeralMessageToEventChannel(event, "That idea replacement is no longer valid.");
                return;
            }
            replaceIdea(game, oldId, replacementId);
            displayIdeas(game);
        } else if ("milestone".equals(type)) {
            MilestoneModel milestone = Mapper.getMilestones().get(oldId);
            if (milestone == null
                    || !getCurrentMilestonesForType(game, milestone.getType()).contains(oldId)
                    || !getEligibleMilestones(game.getAge(), milestone.getType(), oldId, game.isUsesDefyingDestiny())
                            .contains(replacementId)) {
                MessageHelper.sendEphemeralMessageToEventChannel(
                        event, "That milestone replacement is no longer valid.");
                return;
            }
            replaceMilestone(game, oldId, replacementId);
            displayMilestones(game);
        } else {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That replacement option is invalid.");
            return;
        }

        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                event.getUser().getEffectiveName() + " replaced " + oldId + " with " + replacementId + ".");
        royalMarriageReturn(game);
    }

    private static boolean isReplaceableIdea(Game game, String ideaId, IdeaModel idea) {
        return !idea.isBasicIdea() && game.getPlayersWhoResearchedIdea(ideaId).isEmpty();
    }

    private static List<String> getCurrentMilestones(Game game) {
        List<String> milestones = new ArrayList<>();
        milestones.addAll(game.getEconomicMilestones());
        milestones.addAll(game.getExpansionMilestones());
        milestones.addAll(game.getPoliticalMilestones());
        milestones.addAll(game.getWarfareMilestones());
        return milestones;
    }

    private static List<String> getCurrentMilestonesForType(Game game, String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "economic", "economics" -> game.getEconomicMilestones();
            case "expansion" -> game.getExpansionMilestones();
            case "political", "politics" -> game.getPoliticalMilestones();
            case "warfare" -> game.getWarfareMilestones();
            default -> throw new IllegalArgumentException("Invalid milestone type: " + type);
        };
    }

    private static void setMilestonesForType(Game game, String type, List<String> milestones) {
        switch (type.toLowerCase(Locale.ROOT)) {
            case "economic", "economics" -> game.setEconomicMilestones(milestones);
            case "expansion" -> game.setExpansionMilestones(milestones);
            case "political", "politics" -> game.setPoliticalMilestones(milestones);
            case "warfare" -> game.setWarfareMilestones(milestones);
            default -> throw new IllegalArgumentException("Invalid milestone type: " + type);
        }
    }

    public static void royalMarriageReturn(Game game) {
        List<Player> turnOrder = getPlayersInTurnOrder(game);
        for (Player player : turnOrder) {
            if (!player.getRoyalMarriages().isEmpty()) {
                player.scorePrestige(1, "having at least one Royal Marriage at the end of the age");
            }
        }
        offerNextRoyalMarriageReturnChoice(game, turnOrder, 0);
    }

    private static void offerNextRoyalMarriageReturnChoice(Game game, List<Player> turnOrder, int startIndex) {
        Player player = getNextRoyalMarriageReturnPlayer(turnOrder, startIndex);
        if (player != null) {
            List<Button> buttons = new ArrayList<>();
            String buttonPrefix = player.getRealmCheckerPrefix();
            for (String realm : getRoyalMarriageRemovalOptions(game, player)) {
                buttons.add(
                        Buttons.red(buttonPrefix + "royalMarriageRemove~" + realm, "Remove marriage with " + realm));
            }
            buttons.add(Buttons.gray(buttonPrefix + "royalMarriagePay", "Pay 2 Diplomatic Power"));
            MessageHelper.sendMessageToChannel(
                    player.getActionsChannel(),
                    player.getRepresentation(true)
                            + " must remove one Royal Marriage (an NPR marriage if possible) or pay 2 Diplomatic Power.",
                    buttons);
            return;
        }

        DrawCardsPhaseService.drawCardsPhase(game);
    }

    static Player getNextRoyalMarriageReturnPlayer(List<Player> turnOrder, int startIndex) {
        for (int i = startIndex; i < turnOrder.size(); i++) {
            Player player = turnOrder.get(i);
            if (!player.isBot() && !player.getRoyalMarriages().isEmpty()) {
                return player;
            }
        }
        return null;
    }

    static List<Player> getPlayersInTurnOrder(Game game) {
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

    static List<String> getRoyalMarriageRemovalOptions(Game game, Player player) {
        List<String> nprMarriages = player.getRoyalMarriages().stream()
                .filter(realm -> game.getPlayerByRealmOrColor(realm) == null)
                .toList();
        return nprMarriages.isEmpty() ? new ArrayList<>(player.getRoyalMarriages()) : nprMarriages;
    }

    @ButtonHandler("royalMarriageRemove~")
    public static void removeRoyalMarriage(Game game, Player player, ButtonInteractionEvent event, String buttonID) {
        String[] parts = buttonID.split("~", 2);
        if (parts.length != 2) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That Royal Marriage choice is invalid.");
            return;
        }
        String realm = getRoyalMarriageRemovalOptions(game, player).stream()
                .filter(option -> option.equalsIgnoreCase(parts[1]))
                .findFirst()
                .orElse(null);
        if (realm == null) {
            MessageHelper.sendEphemeralMessageToEventChannel(event, "That marriage is no longer available to remove.");
            return;
        }

        Player counterpart = removeRoyalMarriageAndReciprocate(game, player, realm);
        Helper.deleteButtons(event);
        String message = player.getRepresentation() + " removed their Royal Marriage with " + realm + ".";
        if (counterpart != null) {
            message += " " + counterpart.getRepresentation() + " also lost the reciprocal Royal Marriage with "
                    + player.getRealm() + ".";
        }
        MessageHelper.sendMessageToChannel(event.getMessageChannel(), message);
        continueRoyalMarriageReturn(game, player);
    }

    @ButtonHandler("royalMarriagePay")
    public static void payRoyalMarriagePenalty(Game game, Player player, ButtonInteractionEvent event) {
        if (player.getRoyalMarriages().isEmpty()) {
            Helper.deleteButtons(event);
            MessageHelper.sendEphemeralMessageToEventChannel(
                    event, "You have no Royal Marriages left to resolve, so no payment is required.");
            return;
        }
        int previousPower = player.getDiploPower();
        player.setDiploPower(previousPower - 2);
        Helper.deleteButtons(event);
        MessageHelper.sendMessageToChannel(
                event.getMessageChannel(),
                player.getRepresentation() + " paid 2 Diplomatic Power (" + previousPower + " -> "
                        + player.getDiploPower() + ") to keep their Royal Marriages.");
        continueRoyalMarriageReturn(game, player);
    }

    private static void continueRoyalMarriageReturn(Game game, Player player) {
        List<Player> turnOrder = getPlayersInTurnOrder(game);
        int currentIndex = -1;
        for (int i = 0; i < turnOrder.size(); i++) {
            if (turnOrder.get(i) == player) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex < 0) {
            throw new IllegalStateException("Royal Marriage player is not in the game's turn order.");
        }
        offerNextRoyalMarriageReturnChoice(game, turnOrder, currentIndex + 1);
    }

    static Player removeRoyalMarriageAndReciprocate(Game game, Player player, String realm) {
        if (!removeOneRoyalMarriage(player, realm)) {
            throw new IllegalStateException("Royal Marriage is no longer held by " + player.getRealm() + ": " + realm);
        }
        Player counterpart = game.getPlayerByRealmOrColor(realm);
        if (counterpart != null && removeOneRoyalMarriage(counterpart, player.getRealm())) {
            return counterpart;
        }
        return null;
    }

    private static boolean removeOneRoyalMarriage(Player player, String realm) {
        for (int i = 0; i < player.getRoyalMarriages().size(); i++) {
            if (player.getRoyalMarriages().get(i).equalsIgnoreCase(realm)) {
                player.getRoyalMarriages().remove(i);
                return true;
            }
        }
        return false;
    }

    public static void prepareEventDeck(Game game) {
        int eventsForAge = (game.getGamePlayers().size() + 1) * 4;
        List<String> slice = game.getEventDeck()
                .subList(0, Math.min(eventsForAge, game.getEventDeck().size()));
        game.getEventDeckForCurrentAge().addAll(slice);
        slice.clear();
    }

    public static void replaceUnresearchedIdeas(Game game) {
        Map<String, IdeaModel> ideas = Mapper.getIdeas();
        List<String> administrativeIdeas =
                replaceEligibleIdeasInList(game, game.getAdministrativeIdeas(), "administrative", ideas);
        List<String> diplomaticIdeas = replaceEligibleIdeasInList(game, game.getDiplomaticIdeas(), "diplomatic", ideas);
        List<String> militaryIdeas = replaceEligibleIdeasInList(game, game.getMilitaryIdeas(), "military", ideas);

        game.setAdministrativeIdeas(administrativeIdeas);
        game.setDiplomaticIdeas(diplomaticIdeas);
        game.setMilitaryIdeas(militaryIdeas);
        displayIdeas(game);
    }

    public static void replaceIdea(Game game, String ideaId) {
        IdeaModel idea = getReplaceableIdea(game, ideaId);
        List<String> currentIdeas = getCurrentIdeasForType(game, idea.getType());
        List<String> candidates = getEligibleReplacementIdeas(game, idea.getType(), new HashSet<>(currentIdeas));
        if (candidates.isEmpty()) {
            throw new IllegalStateException(
                    "No " + idea.getType() + " ideas available at or before age " + game.getAge() + ".");
        }
        replaceIdea(game, ideaId, candidates.get(ThreadLocalRandom.current().nextInt(candidates.size())));
    }

    public static void replaceIdea(Game game, String ideaId, String replacementId) {
        IdeaModel idea = getReplaceableIdea(game, ideaId);
        List<String> currentIdeas = getCurrentIdeasForType(game, idea.getType());
        int index = currentIdeas.indexOf(ideaId);
        Set<String> excludedIdeas = new HashSet<>(currentIdeas);
        if (!getEligibleReplacementIdeas(game, idea.getType(), excludedIdeas).contains(replacementId)) {
            throw new IllegalArgumentException("Invalid replacement idea for " + ideaId + ": " + replacementId);
        }
        List<String> updatedIdeas = new ArrayList<>(currentIdeas);
        updatedIdeas.set(index, replacementId);
        setIdeasForType(game, idea.getType(), updatedIdeas);
    }

    private static IdeaModel getReplaceableIdea(Game game, String ideaId) {
        Map<String, IdeaModel> ideas = Mapper.getIdeas();
        IdeaModel idea = ideas.get(ideaId);
        if (idea == null) {
            throw new IllegalArgumentException("Unknown idea: " + ideaId);
        }
        if (idea.isBasicIdea()) {
            throw new IllegalStateException("Cannot replace a basic idea: " + ideaId);
        }
        if (!game.getPlayersWhoResearchedIdea(ideaId).isEmpty()) {
            throw new IllegalStateException("Cannot replace an idea researched by a player: " + ideaId);
        }
        List<String> currentIdeas = getCurrentIdeasForType(game, idea.getType());
        int index = currentIdeas.indexOf(ideaId);
        if (index < 0) {
            throw new IllegalArgumentException("Idea is not currently displayed: " + ideaId);
        }
        return idea;
    }

    private static List<String> replaceEligibleIdeasInList(
            Game game, List<String> currentIdeas, String type, Map<String, IdeaModel> ideas) {
        List<String> updatedIdeas = new ArrayList<>(currentIdeas);
        Set<String> excludedIdeas = new HashSet<>(currentIdeas);
        for (int i = 0; i < currentIdeas.size(); i++) {
            String ideaId = currentIdeas.get(i);
            IdeaModel idea = ideas.get(ideaId);
            if (idea == null) {
                throw new IllegalStateException("Unknown displayed idea: " + ideaId);
            }
            if (idea.isBasicIdea() || !game.getPlayersWhoResearchedIdea(ideaId).isEmpty()) {
                continue;
            }

            String replacement = getRandomReplacementIdea(game, type, excludedIdeas);
            updatedIdeas.set(i, replacement);
            excludedIdeas.add(replacement);
        }
        return updatedIdeas;
    }

    private static String getRandomReplacementIdea(Game game, String type, Set<String> excludedIdeas) {
        List<String> candidates = getEligibleReplacementIdeas(game, type, excludedIdeas);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("No " + type + " ideas available at or before age " + game.getAge() + ".");
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    private static List<String> getEligibleReplacementIdeas(Game game, String type, Set<String> excludedIdeas) {
        return Mapper.getIdeas().values().stream()
                .filter(idea -> idea.getType().equalsIgnoreCase(type))
                .filter(idea -> idea.getAge() <= game.getAge())
                .map(IdeaModel::getId)
                .filter(ideaId -> !excludedIdeas.contains(ideaId))
                .toList();
    }

    private static List<String> getCurrentIdeasForType(Game game, String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "administrative" -> game.getAdministrativeIdeas();
            case "diplomatic" -> game.getDiplomaticIdeas();
            case "military" -> game.getMilitaryIdeas();
            default -> throw new IllegalArgumentException("Invalid idea type: " + type);
        };
    }

    private static void setIdeasForType(Game game, String type, List<String> ideas) {
        switch (type.toLowerCase(Locale.ROOT)) {
            case "administrative" -> game.setAdministrativeIdeas(ideas);
            case "diplomatic" -> game.setDiplomaticIdeas(ideas);
            case "military" -> game.setMilitaryIdeas(ideas);
            default -> throw new IllegalArgumentException("Invalid idea type: " + type);
        }
    }

    public static void refreshMilestones(Game game) {
        int age = game.getAge();
        String economicMilestone = getRandomMilestone(age, "economics", null, game.isUsesDefyingDestiny());
        String expansionMilestone = getRandomMilestone(age, "expansion", null, game.isUsesDefyingDestiny());
        String politicalMilestone = getRandomMilestone(age, "politics", null, game.isUsesDefyingDestiny());
        String warfareMilestone = getRandomMilestone(age, "warfare", null, game.isUsesDefyingDestiny());

        game.setEconomicMilestones(new ArrayList<>(List.of(economicMilestone)));
        game.setExpansionMilestones(new ArrayList<>(List.of(expansionMilestone)));
        game.setPoliticalMilestones(new ArrayList<>(List.of(politicalMilestone)));
        game.setWarfareMilestones(new ArrayList<>(List.of(warfareMilestone)));
        displayMilestones(game);
    }

    public static void refreshMilestoneForType(Game game, String type) {
        if (type == null) {
            throw new IllegalArgumentException("Milestone type cannot be null.");
        }
        String normalizedType = type.toLowerCase(Locale.ROOT);
        switch (normalizedType) {
            case "economic", "economics" ->
                game.setEconomicMilestones(new ArrayList<>(
                        List.of(getReplacementMilestone(game, "economics", game.getEconomicMilestones()))));
            case "expansion" ->
                game.setExpansionMilestones(new ArrayList<>(
                        List.of(getReplacementMilestone(game, "expansion", game.getExpansionMilestones()))));
            case "political", "politics" ->
                game.setPoliticalMilestones(new ArrayList<>(
                        List.of(getReplacementMilestone(game, "politics", game.getPoliticalMilestones()))));
            case "warfare" ->
                game.setWarfareMilestones(new ArrayList<>(
                        List.of(getReplacementMilestone(game, "warfare", game.getWarfareMilestones()))));
            default -> throw new IllegalArgumentException("Invalid milestone type: " + type);
        }
        displayMilestones(game);
    }

    private static String getReplacementMilestone(Game game, String type, List<String> currentMilestones) {
        if (currentMilestones.size() != 1) {
            throw new IllegalStateException("Expected exactly one current " + type + " milestone.");
        }
        return getRandomMilestone(game.getAge(), type, currentMilestones.getFirst(), game.isUsesDefyingDestiny());
    }

    public static void replaceMilestone(Game game, String milestoneId, String replacementId) {
        MilestoneModel milestone = Mapper.getMilestones().get(milestoneId);
        if (milestone == null) {
            throw new IllegalArgumentException("Unknown milestone: " + milestoneId);
        }
        List<String> currentMilestones = getCurrentMilestonesForType(game, milestone.getType());
        int index = currentMilestones.indexOf(milestoneId);
        if (index < 0) {
            throw new IllegalArgumentException("Milestone is not currently displayed: " + milestoneId);
        }
        if (!getEligibleMilestones(game.getAge(), milestone.getType(), milestoneId, game.isUsesDefyingDestiny())
                .contains(replacementId)) {
            throw new IllegalArgumentException(
                    "Invalid replacement milestone for " + milestoneId + ": " + replacementId);
        }
        List<String> updatedMilestones = new ArrayList<>(currentMilestones);
        updatedMilestones.set(index, replacementId);
        setMilestonesForType(game, milestone.getType(), updatedMilestones);
    }

    static String getRandomMilestone(int age, String type, String excludedMilestone, boolean dd) {
        List<String> candidates = getEligibleMilestones(age, type, excludedMilestone, dd);
        if (candidates.isEmpty()) {
            throw new IllegalStateException("No " + type + " milestones available for age " + age + ".");
        }
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    private static List<String> getEligibleMilestones(int age, String type, String excludedMilestone, boolean dd) {
        return Mapper.getMilestones().values().stream()
                .filter(milestone -> milestone.getAge() == age)
                .filter(milestone -> dd || milestone.getSource() == ComponentSource.base)
                .filter(milestone -> type.equalsIgnoreCase(milestone.getType()))
                .map(MilestoneModel::getId)
                .filter(milestone -> !milestone.equals(excludedMilestone))
                .toList();
    }

    private static void displayMilestones(Game game) {
        MessageHelper.sendMessageWithFile(
                game.getActionsChannel(),
                FileUploadService.createFileUpload(GameImageHelper.getMilestonesImage(game), "milestones"),
                "The milestones for Age " + game.getAge() + " have been updated.",
                false);
    }

    private static void displayIdeas(Game game) {
        MessageHelper.sendMessageWithFile(
                game.getActionsChannel(),
                FileUploadService.createFileUpload(GameImageHelper.getIdeasImage(game), "ideas"),
                "The ideas have been updated.",
                false);
    }
}
