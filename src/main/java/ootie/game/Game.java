package ootie.game;

import java.util.AbstractMap.SimpleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.Setter;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import ootie.discord.JdaService;
import ootie.helpers.Constants;
import ootie.image.Mapper;
import ootie.json.JsonMapperManager;
import ootie.message.MessageHelper;
import ootie.model.ActionCardModel;
import ootie.model.ProvinceModel;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.json.JsonMapper;

public class Game extends GameProperties {
    private static final JsonMapper mapper = JsonMapperManager.basic();

    @Setter
    @Getter
    private Map<String, Player> players = new LinkedHashMap<>();

    public List<Player> getGamePlayers() {
        return new ArrayList<>(getPlayers().values());
    }

    public List<Player> getNotBotPlayers() {
        ArrayList<Player> players = new ArrayList<>();
        for (Player p : getGamePlayers()) {
            if (!p.isBot()) {
                players.add(p);
            }
        }
        return players;
    }

    @Setter
    @Getter
    private Date lastActivePlayerChange = new Date(0);

    private boolean autoPingEnabled;

    public Player getActivePlayer() {
        if (getActivePlayerID() != null) {
            return getPlayer(getActivePlayerID());
        }
        return null;
    }

    @Getter
    @Setter
    private List<String> savedButtons = new ArrayList<>();

    private boolean hasEnded;
    private boolean isActive;

    private List<SimpleEntry<String, String>> tileNameAutocompleteOptionsCache;

    private final Set<String> runDataMigrations = new HashSet<>();

    public Game getSelf() {
        return this;
    }

    public String getMainDefender(String area) {
        Player activePlayer = getActivePlayer();
        if (activePlayer == null) {
            return null;
        }

        for (Player player : getGamePlayers()) {
            if (player == activePlayer
                    || activePlayer.getAtWarWith().stream()
                            .noneMatch(realm -> realm.equalsIgnoreCase(player.getRealm()))
                    || !hasUnitsInArea(player, area)) {
                continue;
            }
            return player.getRealm();
        }
        return null;
    }

    private boolean hasUnitsInArea(Player player, String area) {
        if (Mapper.getAreas().containsKey(area)) {
            if (player.getSingularInfantry().stream().anyMatch(infantry -> infantry.equalsIgnoreCase(area))) {
                return true;
            }
            return armyHasUnitsAt(player.getArmy1(), area)
                    || armyHasUnitsAt(player.getArmy2(), area)
                    || armyHasUnitsAt(player.getArmy3(), area);
        }

        int[] lightShips = player.getLightShips().entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(area))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        if (lightShips != null && lightShips.length > 0 && lightShips[0] > 0) {
            return true;
        }
        Fleet fleet = player.getFleet();
        return area.equalsIgnoreCase(fleet.getLocation())
                && fleet.getGalleys() + fleet.getLightShips() + fleet.getHeavyShips() > 0;
    }

    private static boolean armyHasUnitsAt(Army army, String area) {
        return area.equalsIgnoreCase(army.getLocation())
                && army.getInfantry()
                                + army.getAlliedInfantry()
                                + army.getMercenaryInfantry()
                                + army.getCavalry()
                                + army.getAlliedCavalry()
                                + army.getMercenaryCavalry()
                                + army.getArtillery()
                                + army.getAlliedArtillery()
                                + army.getMercenaryArtillery()
                        > 0;
    }

    public Game() {
        long currentTimeMillis = System.currentTimeMillis();
    }

    public String getPing() {
        Role role = getGameRole();
        if (role != null) {
            return role.getAsMention();
        }
        StringBuilder sb = new StringBuilder(getName()).append(' ');
        for (String playerID : getPlayers().keySet()) {
            User user = JdaService.jda.getUserById(playerID);
            if (user != null) sb.append(user.getAsMention()).append(' ');
        }
        return sb.toString();
    }

    public TextChannel getActionsChannel() {
        return getMainGameChannel();
    }

    public Guild getGuild() {
        if (JdaService.jda != null && StringUtils.isNumeric(getGuildID())) {
            return JdaService.jda.getGuildById(getGuildID());
        }

        TextChannel actionsChannel = getActionsChannel();
        if (actionsChannel != null) {
            return actionsChannel.getGuild();
        }

        return null;
    }

    public Player getWinner() {
        Player p = null;
        int highestScore = 0;
        for (Player player : getGamePlayers()) {
            if (player.getPrestige() > highestScore) {
                p = player;
                continue;
            }
            if (player.getPrestige() == highestScore && p != null) {
                if (player.getTotalMonarchPower() > p.getTotalMonarchPower()) {
                    p = player;
                    continue;
                }
                if (player.getTotalMonarchPower() == p.getTotalMonarchPower()) {
                    if (player.getDucats() > p.getDucats()) {
                        p = player;
                        continue;
                    }
                    if (player.getDucats() == p.getDucats()) {
                        p = null;
                        continue;
                    }
                }
            }
        }
        return p;
    }

    private Role getGameRole() {
        if (getGuild() == null) {
            return null;
        }
        for (Role role : getGuild().getRoles()) {
            if (getName().equals(role.getName().toLowerCase())) {
                return role;
            }
        }
        return null;
    }

    public List<Player> getCatholicPRRealms() {
        List<Player> players = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            if ("Catholic".equalsIgnoreCase(player.getStateReligion())
                    || "Counter-Reformed".equalsIgnoreCase(player.getStateReligion())) {
                players.add(player);
            }
        }
        return players;
    }

    public List<Player> getCommittedToCrusadeRealms() {
        List<Player> players = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            if (player.isCommittedToCrusade()) {
                players.add(player);
            }
        }
        return players;
    }

    public void increaseWaitCount(Player player, int amount) {
        int waitAmount = amount;
        if (!getStoredValue(player.getRealm() + "waitAmount").isEmpty()) {
            waitAmount += Integer.parseInt(getStoredValue(player.getRealm() + "waitAmount"));
        }
        setStoredValue(player.getRealm() + "waitAmount", "" + waitAmount);
    }

    public boolean decreaseWaitCount(Player player) {
        int waitAmount = 0;
        if (!getStoredValue(player.getRealm() + "waitAmount").isEmpty()) {
            waitAmount += Integer.parseInt(getStoredValue(player.getRealm() + "waitAmount"));
        }
        waitAmount--;
        setStoredValue(player.getRealm() + "waitAmount", "" + waitAmount);
        return waitAmount == 0;
    }

    public Player addPlayer(String id, String name) {
        Player player = new Player(this);
        player.setUserID(id);
        player.setUserName(name);
        players.put(id, player);
        return player;
    }

    public int getTaxValueOfProvince(String prov) {
        for (Player player : getGamePlayers()) {
            if (player.getSmallProvinces().contains(prov)) {
                return 1;
            }
            if (player.getLargeProvinces().contains(prov)) {
                return 2;
            }
        }
        ProvinceModel provM = Mapper.getProvinces().get(prov);
        if (provM.isLarge()) {
            return 2;
        }
        return 1;
    }

    public List<String> getUnoccupiedTerritories() {

        List<String> unoccupiedTerritories = new ArrayList<>();
        for (ProvinceModel prov : Mapper.getProvinces().values()) {
            if (prov.getTerritoryNumber() > 0) {
                boolean occupied = false;
                for (Player player : getGamePlayers()) {
                    if (player.getAllProvinces(true).contains(prov.getID())) {
                        occupied = true;
                        break;
                    }
                }
                if (!occupied) {
                    unoccupiedTerritories.add(prov.getID());
                }
            }
        }
        return unoccupiedTerritories;
    }

    public Player getNextPlayer(Player player) {
        List<String> playerOrder = new ArrayList<>();
        playerOrder.addAll(getPlayerOrder());
        Collections.rotate(playerOrder, -1 * playerOrder.indexOf(player.getRealm()) - 1);
        for (String realm : playerOrder) {
            Player p2 = getPlayerByRealmOrColor(realm);
            if (!p2.isPassed()) {
                return p2;
            }
        }
        return null;
    }

    public List<Player> getPassedPlayers() {
        List<Player> passed = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            if (player.isPassed()) {
                passed.add(player);
            }
        }
        return passed;
    }

    public boolean isUncontestedPapalController(Player bot) {
        boolean isUncontestedPapalController = true;
        List<String> cardinals = new ArrayList<>();
        cardinals.addAll(getNonRomaCardinals());
        if (getRomaCardinal() != null && getRomaCardinal().isEmpty()) {
            cardinals.add(getRomaCardinal());
        }
        Map<String, Integer> cardinalCounts = new HashMap<>();
        for (String cardinal : cardinals) {
            cardinalCounts.put(cardinal, cardinalCounts.getOrDefault(cardinal, 0) + 1);
        }
        int botCardinalCount = cardinalCounts.getOrDefault(bot.getRealm(), 0);
        for (Map.Entry<String, Integer> entry : cardinalCounts.entrySet()) {
            if (!entry.getKey().equals(bot.getRealm()) && entry.getValue() >= botCardinalCount) {
                isUncontestedPapalController = false;
                break;
            }
        }
        return isUncontestedPapalController;
    }

    public Player getPapalController() {
        List<String> cardinals = new ArrayList<>();
        if (getRomaCardinal() != null && getRomaCardinal().isEmpty()) {
            cardinals.add(getRomaCardinal());
        }
        cardinals.addAll(getNonRomaCardinals());

        Map<String, Integer> cardinalCounts = new HashMap<>();
        for (String cardinal : cardinals) {
            cardinalCounts.put(cardinal, cardinalCounts.getOrDefault(cardinal, 0) + 1);
        }
        Player papalController = null;
        int maxCount = 0;
        for (Map.Entry<String, Integer> entry : cardinalCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                papalController = getPlayerByRealmOrColor(entry.getKey());
            } else if (entry.getValue() == maxCount) {
                for (String cardinal : cardinals) {
                    if (cardinal.equals(entry.getKey())) {
                        papalController = getPlayerByRealmOrColor(entry.getKey());
                        break;
                    }
                    if (cardinal.equals(papalController.getRealm())) {
                        break;
                    }
                }
            }
        }
        return papalController;
    }

    public boolean canPlayerTakeANormalTurn(Player player) {
        String key = "remainingPlayersWithTurn";
        if (!getStoredValue("passMoneyRanOut").isEmpty() && !getStoredValue(key).contains(player.getRealm())) {
            return false;
        } else {
            setStoredValue(key, getStoredValue(key).replace(player.getRealm(), ""));
            return true;
        }
    }

    public boolean isProvinceOccupied(String province) {
        for (Player p : getGamePlayers()) {
            if (p.getOccupiedProvinces().contains(province)) {
                return true;
            }
        }
        if (getRebelOccupiedProvinces().contains(province)) {
            return true;
        }
        return false;
    }

    public Player getProvinceOwner(String province) {
        Player owner = null;
        for (Player player : getGamePlayers()) {
            if (player.getAllProvinces(true).contains(province)) {
                return player;
            }
        }
        return owner;
    }

    public List<Player> getPlayersWhoCompletedMilestone(String milestone) {
        List<Player> milestonePs = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            if (player.getCompletedMilestones().contains(milestone)) {
                milestonePs.add(player);
            }
        }
        return milestonePs;
    }

    public List<Player> getPlayersWhoResearchedIdea(String idea) {
        List<Player> ideaPs = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            if (player.getIdeas().contains(idea)) {
                ideaPs.add(player);
            }
        }
        return ideaPs;
    }

    public void convertArea(String area, String religion) {
        getConvertedAreas().put(area, religion);
    }

    public int getProvinceTaxValue(String province) {
        Player owner = getProvinceOwner(province);
        if (owner != null) {
            if (owner.getLargeProvinces().contains(province)) {
                return 2;
            } else {
                return 1;
            }
        } else {
            ProvinceModel prov = Mapper.getProvinces().get(province);
            if (prov.isLarge()) {
                return 2;
            }
        }
        return 1;
    }

    public List<String> getInfluenceInArea(String area) {
        List<String> influence = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            for (String inf : player.getInfluence()) {
                if (inf.equalsIgnoreCase(area)) {
                    influence.add(player.getColor());
                }
            }
        }
        return influence;
    }

    public List<String> getClaimsInArea(String area) {
        List<String> claims = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            for (String claim : player.getClaims()) {
                if (claim.equalsIgnoreCase(area)) {
                    claims.add(player.getColor());
                }
            }
        }
        return claims;
    }

    public List<String> getRealmsWithUnitsInArea(String area) {
        List<String> realms = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            for (String inf : player.getSingularInfantry()) {
                if (inf.equalsIgnoreCase(area)) {
                    realms.add(player.getRealm());
                }
            }
            if (area.equalsIgnoreCase(player.getArmy1().getLocation())
                    || area.equalsIgnoreCase(player.getArmy2().getLocation())
                    || area.equalsIgnoreCase(player.getArmy3().getLocation())
                    || area.equalsIgnoreCase(player.getFleet().getLocation())) {
                realms.add(player.getRealm());
            }
            int[] ships = player.getLightShips().get(area);
            if (ships != null && ships.length != 0) {
                realms.add(player.getRealm());
            }
        }

        for (String rebel : getRebels()) {
            if (rebel.equalsIgnoreCase(area)) {
                realms.add("rebel");
            }
        }

        return realms;
    }

    public List<String> getUnitsInArea(String area) {
        List<String> units = new ArrayList<>();
        for (Player player : getGamePlayers()) {
            for (String inf : player.getSingularInfantry()) {
                if (inf.equalsIgnoreCase(area)) {
                    units.add(player.getColor() + "_infantry");
                }
            }
            if (area.equalsIgnoreCase(player.getArmy1().getLocation())) {
                units.add(player.getColor() + "_army1");
            }
            if (area.equalsIgnoreCase(player.getArmy2().getLocation())) {
                units.add(player.getColor() + "_army2");
            }
            if (area.equalsIgnoreCase(player.getArmy3().getLocation())) {
                units.add(player.getColor() + "_army3");
            }
            if (area.equalsIgnoreCase(player.getFleet().getLocation())) {
                units.add(player.getColor() + "_fleet");
            }
            int[] ships = player.getLightShips().get(area);
            if (ships != null && ships.length != 0) {
                for (int x = 0; x < ships[0]; x++) {
                    if (x < ships[1]) {
                        units.add(player.getColor() + "_ship_protected");
                    } else {
                        units.add(player.getColor() + "_ship_unprotected");
                    }
                }
            }
        }

        for (String rebel : getRebels()) {
            if (rebel.equalsIgnoreCase(area)) {
                units.add("rebel_rebel");
            }
        }

        return units;
    }

    public TextChannel getMainGameChannel() {
        if (JdaService.jda == null) return null;
        try {
            return JdaService.jda.getTextChannelById(getSavedChannelID());
        } catch (Exception e) {
            List<TextChannel> gameChannels =
                    JdaService.jda.getTextChannelsByName(getName() + Constants.ACTIONS_CHANNEL_SUFFIX, true);
            if (gameChannels.size() == 1) {
                TextChannel mainGameChannel = gameChannels.getFirst();
                setSavedChannelID(mainGameChannel.getId());
                return mainGameChannel;
            }
        }
        return null;
    }

    public Player getPlayer(String id) {
        return players.get(id);
    }

    public Player getPlayerByRealmOrColor(String id) {
        if (id == null) {
            return null;
        }
        for (Player p : players.values()) {
            if (id.equalsIgnoreCase(p.getColor()) || id.equalsIgnoreCase(p.getRealm())) {
                return p;
            }
        }
        return null;
    }

    public void addActionCard(String id) {
        ActionCardModel mod = Mapper.getActionCards().get(id);
        if (mod != null) {
            switch (mod.getType()) {
                case "administrative":
                    getAdministrativeActionCardDeck().add(mod.getId());
                    Collections.shuffle(getAdministrativeActionCardDeck());
                    break;
                case "military":
                    getMilitaryActionCardDeck().add(mod.getId());
                    Collections.shuffle(getMilitaryActionCardDeck());
                    break;
                case "diplomatic":
                    getDiplomaticActionCardDeck().add(mod.getId());
                    Collections.shuffle(getDiplomaticActionCardDeck());
                    break;
            }
        }
    }

    public void drawActionCard(Player player, String type) {
        if (type == null) {
            throw new IllegalArgumentException("Action Card type cannot be null");
        }

        switch (type.toLowerCase(Locale.ROOT)) {
            case "administrative" ->
                drawFromActionCardDeck(
                        player,
                        "Administrative",
                        getAdministrativeActionCardDeck(),
                        getAdministrativeActionCardDeckDiscard());
            case "military" ->
                drawFromActionCardDeck(
                        player, "Military", getMilitaryActionCardDeck(), getMilitaryActionCardDeckDiscard());
            case "diplomatic" ->
                drawFromActionCardDeck(
                        player, "Diplomatic", getDiplomaticActionCardDeck(), getDiplomaticActionCardDeckDiscard());
            default -> throw new IllegalArgumentException("Unknown Action Card type: " + type);
        }
    }

    private void drawFromActionCardDeck(Player player, String type, List<String> deck, List<String> discardPile) {
        if (deck.isEmpty()) {
            if (discardPile.isEmpty()) {
                throw new IllegalStateException(
                        "Cannot draw an Action Card: the " + type + " deck and discard pile are empty.");
            }

            List<String> cardsToShuffle;
            List<String> cardsLeftInDiscard;
            if (discardPile.size() > 5) {
                int firstTopDiscardIndex = discardPile.size() - 5;
                cardsToShuffle = new ArrayList<>(discardPile.subList(0, firstTopDiscardIndex));
                cardsLeftInDiscard = new ArrayList<>(discardPile.subList(firstTopDiscardIndex, discardPile.size()));
            } else {
                cardsToShuffle = new ArrayList<>(discardPile);
                cardsLeftInDiscard = new ArrayList<>();
            }

            discardPile.clear();
            discardPile.addAll(cardsLeftInDiscard);
            Collections.shuffle(cardsToShuffle);
            deck.addAll(cardsToShuffle);

            String remainingDiscards = cardsLeftInDiscard.isEmpty()
                    ? "No cards remain in the discard pile."
                    : "These cards remain in the discard pile: "
                            + cardsLeftInDiscard.stream()
                                    .map(id -> {
                                        ActionCardModel card =
                                                Mapper.getActionCards().get(id);
                                        if (card == null) {
                                            throw new IllegalStateException(
                                                    "Unknown Action Card in discard pile: " + id);
                                        }
                                        return card.getNameRepresentation();
                                    })
                                    .collect(Collectors.joining(", "))
                            + ".";
            MessageHelper.sendMessageToChannel(
                    getActionsChannel(),
                    "The " + type + " Action Card deck was empty and has been shuffled. " + remainingDiscards);
        }

        player.getActionCards().add(deck.removeFirst());
    }

    public void newGameSetup() {
        // Normal Decks
    }

    /**
     * @param includeDummies also consider dummy players, which control planets in
     *                       some setups (e.g. the
     *                       Unstable Planet target list is built from real players
     *                       and dummies).
     */
}
