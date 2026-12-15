package ootie.helpers;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.actionrow.ActionRowChildComponentUnion;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.replacer.ComponentReplacer;
import net.dv8tion.jda.api.components.tree.MessageComponentTree;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.unions.DefaultGuildChannelUnion;
import net.dv8tion.jda.api.events.interaction.GenericInteractionCreateEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.logging.BotLogger;
import ootie.model.AreaModel;
import ootie.model.ProvinceModel;
import ootie.model.RealmModel;
import org.apache.commons.lang3.function.Consumers;

public final class Helper {

    public static int getCurrentHour() {
        long currentTime = System.currentTimeMillis();
        currentTime /= 1000;
        currentTime %= (60 * 60 * 24);
        currentTime /= (60 * 60);
        return (int) currentTime;
    }

    @ButtonHandler("deleteButtons")
    public static void deleteButtons(ButtonInteractionEvent event) {
        event.getMessage().delete().queue();
    }

    public static void deleteTheOneButton(GenericInteractionCreateEvent event) {
        if (event instanceof ButtonInteractionEvent) {
            deleteButtonAndDeleteMessageIfEmpty(event);
        }
    }

    public static MessageComponentTree getMessageComponentTree(List<Button> buttons) {
        return MessageComponentTree.of(ActionRow.partitionOf(buttons));
    }

    public static void deleteButtonAndDeleteMessageIfEmpty(GenericInteractionCreateEvent event) {
        if (event instanceof ButtonInteractionEvent bevent) {
            deleteButtonAndDeleteMessageIfEmpty(bevent, true);
        }
    }

    public static List<String> getAreasInRealm(Game game, String realm) {
        List<String> areas = new ArrayList<>();
        Player player = game.getPlayerByRealmOrColor(realm);
        if (player != null) {
            for (String prov : player.getAllProvinces(false)) {
                AreaModel area = Helper.getAreaByProvince(prov);
                if (!areas.contains(area.getId())) {
                    areas.add(area.getId());
                }
            }

        } else {
            RealmModel realmM = Mapper.getRealms().get(realm);
            for (String prov : realmM.getProvinces1444()) {
                if (!getRealmOfProvinceOwner(game, prov).equalsIgnoreCase(realm)) {
                    continue;
                }
                AreaModel area = Helper.getAreaByProvince(prov);
                if (!areas.contains(area.getId())) {
                    areas.add(area.getId());
                }
            }
        }
        return areas;
    }

    public static boolean doesPlayerOwnAllProvincesInArea(Player player, String area) {
        AreaModel aM = Mapper.getAreas().get(area);
        for (String prov : aM.getProvinces()) {
            if (!player.getAllProvinces(false).contains(prov)) {
                return false;
            }
        }
        return true;
    }

    public static int getAllInfluenceInNPRAreas(Game game, String realm, Player player) {
        int influence = 0;
        for (String area : getAreasInRealm(game, realm)) {
            List<String> influenceInArea = game.getInfluenceInArea(area);
            influence += Collections.frequency(influenceInArea, player.getColor());
        }
        return influence;
    }

    public static int getBaseTaxOfRealm(Game game, String realm) {
        int baseTax = 0;
        Player player = game.getPlayerByRealmOrColor(realm);
        if (player != null) {
            for (String prov : player.getAllProvinces(false)) {
                if (player.getSmallProvinces().contains(prov)) {
                    baseTax++;
                } else {
                    baseTax += 2;
                }
            }

        } else {
            RealmModel realmM = Mapper.getRealms().get(realm);
            for (String prov : realmM.getProvinces1444()) {
                if (!getRealmOfProvinceOwner(game, prov).equalsIgnoreCase(realm)) {
                    continue;
                }
                ProvinceModel pM = Mapper.getProvinces().get(prov);
                if (pM.isLarge()) {
                    baseTax += 2;
                } else {
                    baseTax++;
                }
            }
        }
        return baseTax;
    }

    public static List<String> getRealmsInArea(Game game, String area) {
        List<String> realms = new ArrayList<>();
        AreaModel aM = Mapper.getAreas().get(area);
        for (String prov : aM.getProvinces()) {
            boolean foundOwner = false;
            for (Player player : game.getGamePlayers()) {
                if (player.getAllProvinces(false).contains(prov)) {
                    foundOwner = true;
                    if (!realms.contains(player.getRealm())) {
                        realms.add(player.getRealm());
                    }
                    break;
                }
            }
            if (!foundOwner) {
                for (RealmModel realm : Mapper.getRealms().values()) {
                    if (realm.getProvinces1444().contains(prov)) {
                        if (!realms.contains(realm.getID())) {
                            realms.add(realm.getId());
                        }
                        break;
                    }
                }
            }
        }
        return realms;
    }

    public static void deleteButtonAndDeleteMessageIfEmpty(ButtonInteractionEvent event, boolean deleteMessage) {
        int uniqueId = event.getButton().getUniqueId();

        MessageComponentTree updatedTree =
                removeButtonsSafely(event.getMessage().getComponentTree(), b -> b.getUniqueId() == uniqueId);

        deleteButtonAndDeleteMessageIfEmpty(event, updatedTree, deleteMessage);
    }

    public static void deleteButtonAndDeleteMessageIfEmpty(
            ButtonInteractionEvent event, String customButtonId, boolean deleteMessage) {
        MessageComponentTree updatedTree =
                removeButtonsSafely(event.getMessage().getComponentTree(), b -> customButtonId.equals(b.getCustomId()));

        deleteButtonAndDeleteMessageIfEmpty(event, updatedTree, deleteMessage);
    }

    private static MessageComponentTree removeButtonsSafely(MessageComponentTree tree, Predicate<Button> shouldRemove) {
        return tree.replace(ComponentReplacer.of(
                ActionRow.class,
                row -> row.getComponents().stream().anyMatch(c -> c instanceof Button b && shouldRemove.test(b)),
                row -> {
                    List<ActionRowChildComponentUnion> kept = row.getComponents().stream()
                            .filter(c -> !(c instanceof Button b && shouldRemove.test(b)))
                            .toList();

                    // If we'd end up with an empty row, remove the row entirely (null = remove)
                    return kept.isEmpty() ? null : ActionRow.of(kept);
                }));
    }

    private static void deleteButtonAndDeleteMessageIfEmpty(
            ButtonInteractionEvent event, MessageComponentTree updatedTree, boolean deleteMessage) {
        boolean hasRealButton = updatedTree.findAll(Button.class).stream()
                .map(Button::getCustomId)
                .filter(Objects::nonNull)
                .anyMatch(id -> !"deleteButtons".equalsIgnoreCase(id) && !id.contains("ultimateUndo"));
        if (deleteMessage && !hasRealButton) {
            event.getHook().deleteOriginal().queue(Consumers.nop(), BotLogger::catchRestError);
        } else {
            event.getMessage().editMessageComponents(updatedTree).queue(Consumers.nop(), BotLogger::catchRestError);
        }
    }

    /**
     * @return List of Strings
     */
    public static List<String> getListFromCSV(String commaSeparatedString) {
        StringTokenizer tokenizer = new StringTokenizer(commaSeparatedString, ",");
        List<String> values = new ArrayList<>();
        while (tokenizer.hasMoreTokens()) {
            values.add(tokenizer.nextToken().trim());
        }
        return values;
    }

    public static String getRealmOfProvinceOwner(Game game, String province) {
        String owner = null;
        for (Player p : game.getGamePlayers()) {
            if (p.getAllProvinces(true).contains(province)) {
                return p.getRealm();
            }
        }
        for (RealmModel realm : Mapper.getRealms().values()) {
            if (realm.getProvinces1444().contains(province)) {
                owner = realm.getId();
            }
        }

        return owner;
    }

    // Function to find the
    // duplicates in a Stream
    public static <T> Set<T> findDuplicateInList(List<T> list) {
        // Set to store the duplicate elements
        Set<T> items = new HashSet<>();

        // Return the set of duplicate elements
        return list.stream()
                // Set.add() returns false if the element was already present in the set.
                // Hence filter such elements
                .filter(n -> !items.add(n))
                // Collect duplicate elements in the set
                .collect(Collectors.toSet());
    }

    public static String getGuildInviteURL(Guild guild, int uses) {
        return getGuildInviteURL(guild, uses, false);
    }

    public static String getGuildInviteURL(Guild guild, int uses, boolean forever) {
        DefaultGuildChannelUnion defaultChannel = guild.getDefaultChannel();
        if (!(defaultChannel instanceof TextChannel tc)) {
            BotLogger.error("Default channel is not available or is not a text channel on " + guild.getName());
        } else {
            return tc.createInvite()
                    .setMaxUses(uses)
                    .setMaxAge((long) (forever ? 0 : 7), TimeUnit.DAYS)
                    .complete()
                    .getUrl();
        }
        return "Whoops invalid url. Have one of the players on the server generate an invite";
    }

    public static AreaModel getAreaByProvince(String province) {
        for (AreaModel a : Mapper.getAreas().values()) {
            if (a.getProvinces().contains(province)) {
                return a;
            }
        }
        return null;
    }

    public static ProvinceModel getProvinceModel(String province) {
        return Mapper.getProvinces().get(province);
    }

    public static double median(Collection<? extends Number> numbers) {
        if (numbers == null || numbers.isEmpty()) {
            throw new IllegalArgumentException("Cannot calculate median because no numbers were provided.");
        }

        double[] sorted =
                numbers.stream().mapToDouble(Number::doubleValue).sorted().toArray();

        int n = sorted.length;
        return n % 2 != 0 ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0;
    }
}
