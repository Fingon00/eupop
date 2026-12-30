package ootie.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import javax.annotation.Nullable;
import lombok.Getter;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.requests.restaction.ThreadChannelAction;
import net.dv8tion.jda.api.utils.FileUpload;
import ootie.discord.commands.search.SearchImageHelper;
import ootie.discord.utility.DiscordChannelUtility;
import ootie.discord.utility.DiscordErrorUtility;
import ootie.discord.utility.DiscordThreadUtility;
import ootie.helpers.Constants;
import ootie.helpers.Helper;
import ootie.image.Mapper;
import ootie.logging.BotLogger;
import ootie.logging.LogOrigin;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.ProvinceModel;
import ootie.service.emoji.RealmEmojis;
import ootie.service.image.FileUploadService;
import org.apache.commons.lang3.StringUtils;

public class Player extends PlayerProperties {

    private static final int EMBED_FIELD_VALUE_LIMIT = 1024;

    @Getter
    private final Game game;

    // @Getter
    // private final Map<String, Integer> actionCards = new LinkedHashMap<>();

    // @Getter
    // private final Map<String, String> trapCardsPlanets = new LinkedHashMap<>();

    // private @Getter Map<String, Integer> currentProducedUnits = new HashMap<>();

    public Player(Game game) {
        this.game = game;
    }

    public int getTotalMonarchPower() {
        return getDiploPower() + getAdminPower() + getMilitaryPower();
    }

    public boolean is(Player p2) {
        if (p2 == null) return false;
        return getUserID().equals(p2.getUserID());
    }

    /**
     * Searches for the Player's CardsInfo ThreadChannel, or will create a new one if an existing ThreadChannel cannot be retrieved.
     * @return ThreadChannel for the player's cards info
     */
    @Nullable
    public ThreadChannel getCardsInfoThread() {
        return getCardsInfoThread(true);
    }

    public List<String> getAllProvinces(boolean countOccupied) {
        List<String> allProvinces = new ArrayList<>();
        allProvinces.addAll(getSmallProvinces());
        allProvinces.addAll(getLargeProvinces());
        if (!countOccupied) {
            List<String> temp = new ArrayList<>(allProvinces);
            for (String prov : temp) {
                if (game.isProvinceOccupied(prov)) {
                    allProvinces.remove(prov);
                }
            }
        }
        return allProvinces;
    }

    public List<String> getUnoccupiedVassalProvinces() {
        List<String> allV = new ArrayList<>();
        allV.addAll(getVassalProvinces());
        List<String> temp = new ArrayList<>(allV);
        for (String prov : temp) {
            if (game.isProvinceOccupied(prov)) {
                allV.remove(prov);
            }
        }
        return allV;
    }

    @Nullable
    private ThreadChannel getCardsInfoThread(boolean createIfMissing) {
        TextChannel parentChannel = getCardsInfoThreadParentChannel();
        if (parentChannel == null) return null;

        String threadName = getCardsInfoThreadName();
        ThreadChannel foundThread = findCardsInfoThreadByIdOrName(parentChannel, threadName);

        if (foundThread != null) {
            setCardsInfoThreadID(foundThread.getId());
            return foundThread;
        }

        return createIfMissing ? createAndGreetCardsInfoThread(parentChannel, threadName) : null;
    }

    public void spendBotPower(int power) {
        setBotPower(getBotPower() - power);
        setSpentBotPower(getSpentBotPower() + power);
        MessageHelper.sendMessageToChannel(
                getCardsInfoThreadParentChannel(), getUserName() + " spent " + power + " bot power.");
    }

    public String drawBotCard() {
        String botCard = getBotDeck().getFirst();
        FileUpload fileUpload =
                FileUploadService.createFileUpload(SearchImageHelper.getImage("images/Bot Cards/", botCard), "botcard");
        MessageHelper.sendMessageWithFile(
                getCardsInfoThreadParentChannel(), fileUpload, getUserName() + " drew this bot card:", false);
        getBotDeckDiscard().add(botCard);
        return botCard;
    }

    public void scorePrestige(int prestige, String reason) {
        setPrestige(getPrestige() + prestige);
        String announcement =
                getUserName() + " scored " + prestige + " prestige (now at " + getPrestige() + " total prestige)";
        if (reason != null) {
            announcement += " due to " + reason;
        } else {
            announcement += ".";
        }
        MessageHelper.sendMessageToChannel(getCardsInfoThreadParentChannel(), announcement);
    }

    public void gainDucats(int ducats, String reason) {
        setDucats(getDucats() + ducats);
        String announcement = getUserName() + " gained " + ducats + " ducats (now at " + getDucats() + " total ducats)";
        if (reason != null) {
            announcement += " due to " + reason;
        } else {
            announcement += ".";
        }
        MessageHelper.sendMessageToChannel(getCardsInfoThreadParentChannel(), announcement);
    }

    public void loseStability() {
        if (getStability() > -3) {
            setStability(getStability() - 1);
            MessageHelper.sendMessageToChannel(getActionsChannel(), getRepresentation() + " lost 1 stability. ");
        } else {
            if (getAdminPower() > 1) {
                setAdminPower(getAdminPower() - 2);
                MessageHelper.sendMessageToChannel(
                        getActionsChannel(),
                        getRepresentation() + " lost 2 administrative power instead of 1 stability. ");
            } else {
                int missingPower = 2;
                if (getAdminPower() > 0) {
                    setAdminPower(getAdminPower() - 1);
                    MessageHelper.sendMessageToChannel(
                            getActionsChannel(),
                            getRepresentation() + " lost 1 administrative power instead of 1 stability. ");
                    missingPower = 1;
                }
                for (int x = 0; x < missingPower; x++) {
                    if (getMilitaryPower() > 0) {
                        setMilitaryPower(getMilitaryPower() - 1);
                        MessageHelper.sendMessageToChannel(
                                getActionsChannel(),
                                getRepresentation() + " lost 1 military power instead of 1 stability. ");
                    } else {
                        if (getDiploPower() > 0) {
                            setDiploPower(getDiploPower() - 1);
                            MessageHelper.sendMessageToChannel(
                                    getActionsChannel(),
                                    getRepresentation() + " lost 1 diplomatic power instead of 1 stability. ");
                        } else {
                            MessageHelper.sendMessageToChannel(
                                    getActionsChannel(),
                                    getRepresentation() + " ignores the loss of 1 stability due to nothing to lose. ");
                            break;
                        }
                    }
                }
            }
        }
    }

    public List<String> getCoreableAreas() {
        List<String> areas = new ArrayList<>();
        for (String province : getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            if (area.getProvinces().size() == 1) {
                continue;
            }
            if (getCoredAreas().contains(area.getAlias())) {
                continue;
            }
            boolean allOwned = true;
            boolean allCore = true;
            for (String prov : area.getProvinces()) {
                if (!getAllProvinces(false).contains(prov)) {
                    allOwned = false;
                }
                ProvinceModel pro = Mapper.getProvinces().get(prov);
                if (!pro.getRealm1444().equalsIgnoreCase(getRealm())) {
                    allCore = false;
                }
            }
            if (allOwned && !allCore) {
                areas.add(area.getId());
            }
        }

        return areas;
    }

    public int getTaxValueOfArea(String area) {
        AreaModel aM = Mapper.getAreas().get(area);
        int taxValue = 0;
        for (String prov : aM.getProvinces()) {
            if (getLargeProvinces().contains(prov)) {
                taxValue += 2;
            } else {
                taxValue += 1;
            }
        }

        return taxValue;
    }

    public void gainBotPower(int botPower, String reason) {
        setBotPower(getBotPower() + botPower);
        String announcement =
                getUserName() + " gained " + botPower + " bot power (now at " + getBotPower() + " unused bot power)";
        if (reason != null) {
            announcement += " due to " + reason;
        } else {
            announcement += ".";
        }
        MessageHelper.sendMessageToChannel(getCardsInfoThreadParentChannel(), announcement);
    }

    public void adjustMonarchPower(String type, int amount, String reason) {
        if (amount == 0) {
            return;
        }

        String powerName;
        int previousAmount;
        switch (type.toLowerCase(Locale.ROOT)) {
            case "admin", "administrative" -> {
                powerName = "Administrative";
                previousAmount = getAdminPower();
                setAdminPower(previousAmount + amount);
            }
            case "diplo", "diplomatic" -> {
                powerName = "Diplomatic";
                previousAmount = getDiploPower();
                setDiploPower(previousAmount + amount);
            }
            case "military" -> {
                powerName = "Military";
                previousAmount = getMilitaryPower();
                setMilitaryPower(previousAmount + amount);
            }
            default -> throw new IllegalArgumentException("Unknown monarch power type: " + type);
        }

        int currentAmount = previousAmount + amount;
        String action = amount > 0 ? "gained" : "lost";
        String announcement = getUserName() + " " + action + " " + Math.abs(amount) + " " + powerName + " power ("
                + previousAmount + " -> " + currentAmount + ")";
        if (reason != null && !reason.isBlank()) {
            announcement += " due to " + reason;
        }
        announcement += ".";
        MessageHelper.sendMessageToChannel(getCardsInfoThreadParentChannel(), announcement);
    }

    public void completeMilestone(String milestone) {

        MessageHelper.sendMessageToChannel(
                getCardsInfoThreadParentChannel(), getUserName() + " completed the " + milestone + " milestone.");
        int prestigeToScore = 0;
        int numOfPrevPlayers =
                getGame().getPlayersWhoCompletedMilestone(milestone).size();
        if (numOfPrevPlayers == 0) {
            prestigeToScore = 5;
        }
        if (numOfPrevPlayers == 1) {
            prestigeToScore = 3;
        }
        if (numOfPrevPlayers == 1) {
            prestigeToScore = 1;
        }
        if (prestigeToScore > 0) {
            scorePrestige(prestigeToScore, "completing the " + milestone + " milestone.");
        }
        getCompletedMilestones().add(milestone);
    }

    public void researchIdea(String idea) {
        MessageHelper.sendMessageToChannel(
                getCardsInfoThreadParentChannel(), getUserName() + " researched the " + idea + " idea.");
        List<Player> players = getGame().getPlayersWhoResearchedIdea(idea);
        if (players.isEmpty()) {
            scorePrestige(2, "researching the " + idea + " idea.");
        } else {
            if (players.size() < 3) {
                for (Player p2 : players) {
                    p2.scorePrestige(1, "someone else researching the " + idea + " idea");
                }
            }
        }

        getIdeas().add(idea);
    }

    @Nullable
    public ThreadChannel createCardsInfoThread() {

        TextChannel parentChannel = getCardsInfoThreadParentChannel();
        if (parentChannel == null) return null;

        return createCardsInfoThread(parentChannel, getCardsInfoThreadName());
    }

    public void sendCardsInfoThreadGreeting(ThreadChannel thread) {
        MessageHelper.sendMessageToChannel(thread, "Hello! " + getRepresentation() + " This is your private channel.");
    }

    @Nullable
    public TextChannel getCardsInfoThreadParentChannel() {
        TextChannel parentChannel = game.getMainGameChannel();
        if (parentChannel == null && !game.isHasEnded()) {
            BotLogger.warning(
                    new LogOrigin(this),
                    "`Player.getCardsInfoThreadParentChannel`: parent channel is null for game: " + game.getName());
        }
        return parentChannel;
    }

    @Nullable
    public TextChannel getActionsChannel() {
        return getCardsInfoThreadParentChannel();
    }

    private String getCardsInfoThreadName() {
        String userName = getUserName().replace("/", "");
        return DiscordThreadUtility.fitThreadName(
                String.format("%s%s-%s", Constants.CARDS_INFO_THREAD_PREFIX, game.getName(), userName));
    }

    @Nullable
    private ThreadChannel findCardsInfoThreadByIdOrName(TextChannel parentChannel, String name) {
        Long id = getCardsInfoThreadIdLong();
        if (id != null) {
            ThreadChannel thread = retrieveCardsInfoThreadById(parentChannel, id);
            if (thread != null) return thread;
        }
        return DiscordChannelUtility.retrieveFirstThreadChannelByNameIgnoringCase(parentChannel, name)
                .complete();
    }

    private Long getCardsInfoThreadIdLong() {
        String idStr = getCardsInfoThreadID();
        if (StringUtils.isBlank(idStr) || "null".equals(idStr)) return null;
        try {
            return Long.valueOf(idStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public int getTaxIncome() {
        return getSmallProvinces().size()
                + (getLargeProvinces().size() * 2)
                + (getVassalProvinces().size() / 2);
    }

    public List<Player> getAtWarPROpponents() {
        List<Player> opponents = new ArrayList<>();
        for (String opponentRealm : getAtWarWith()) {
            Player opponent = getGame().getPlayerByRealmOrColor(opponentRealm);
            if (opponent != null) {
                opponents.add(opponent);
            }
        }
        return opponents;
    }

    public Player selectOpponentForBotAction(List<Player> opponents) {
        if (opponents.size() == 1) {
            return opponents.get(0);
        }
        int result = new Random().nextInt(6) + 1;
        Player opponent = null;
        String msg = getRepresentation() + " had to roll a die to select an opponent. The die rolled a " + result;
        if (result > 3) {
            msg +=
                    ". This means they will select the highest Prestige player, preferring humans in the case of a tie. ";
            for (Player p : opponents) {
                if (opponent == null) {
                    opponent = p;
                } else {
                    if (p.getPrestige() > opponent.getPrestige()) {
                        opponent = p;
                    } else if (p.getPrestige() == opponent.getPrestige()) {
                        if (!p.isBot() && opponent.isBot()) {
                            opponent = p;
                        }
                    }
                }
            }
        } else {
            msg +=
                    ". This means they will select the highest Tax Income player, preferring humans in the case of a tie. ";
            for (Player p : opponents) {
                if (opponent == null) {
                    opponent = p;
                } else {
                    if (p.getTaxIncome() > opponent.getTaxIncome()) {
                        opponent = p;
                    } else if (p.getTaxIncome() == opponent.getTaxIncome()) {
                        if (!p.isBot() && opponent.isBot()) {
                            opponent = p;
                        }
                    }
                }
            }
        }
        msg += "The opponent selected is: " + opponent.getRepresentation();
        MessageHelper.sendMessageToChannel(game.getMainGameChannel(), msg);

        return opponent;
    }

    private static ThreadChannel retrieveCardsInfoThreadById(TextChannel parentChannel, Long id) {
        try {
            return DiscordChannelUtility.retrieveThreadChannelById(parentChannel.getGuild(), id)
                    .complete();
        } catch (Exception e) {
            if (DiscordErrorUtility.isUnknownChannelError(e)) {
                return null;
            }
            BotLogger.error("**CardsInfoThreadError**", e);
            return null;
            // throw e;
        }
    }

    private ThreadChannel createAndGreetCardsInfoThread(TextChannel parentChannel, String threadName) {
        ThreadChannel thread = createCardsInfoThread(parentChannel, threadName);
        sendCardsInfoThreadGreeting(thread);
        return thread;
    }

    private ThreadChannel createCardsInfoThread(TextChannel parentChannel, String threadName) {
        ThreadChannelAction action = parentChannel
                .createThreadChannel(threadName, true)
                .setAutoArchiveDuration(ThreadChannel.AutoArchiveDuration.TIME_1_WEEK);
        ThreadChannel thread = action.complete();
        setCardsInfoThreadID(thread.getId());
        return thread;
    }

    public String getRepresentation() {
        return getRepresentation(false);
    }

    public String getRepresentation(boolean ping) {
        String realm = getRealm();
        String rep;
        if (isBot() && realm != null) {
            rep = realm + "Bot";
        } else {
            rep = getUserName();
            if (ping) {
                rep = getPing();
            }
            if (realm != null) {
                rep += " **" + realm + "**";
            }
        }

        RealmEmojis realmEmoji = RealmEmojis.findByRealmName(realm);
        return realmEmoji == null ? rep : realmEmoji + " " + rep;
    }

    public String getPing() {
        if (isBot() && getRealm() != null) {
            return getRealm() + "Bot";
        }
        return "<@" + getUserID() + ">";
    }

    public String getRealmCheckerPrefix() {
        return factionButtonChecker();
    }

    public String factionButtonChecker() {
        return "FFCC_" + getRealm() + "_";
    }

    public String dummyPlayerSpoof() {
        return "dummyPlayerSpoof" + getRealm() + "_";
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Player that)) return false;
        return Objects.equals(getUserID(), that.getUserID());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getUserID());
    }
}
