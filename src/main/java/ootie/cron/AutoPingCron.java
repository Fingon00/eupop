package ootie.cron;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import lombok.experimental.UtilityClass;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import ootie.game.Game;
import ootie.game.Player;
import ootie.game.persistence.GameManager;
import ootie.game.persistence.ManagedGame;
import ootie.logging.BotLogger;
import ootie.logging.LogOrigin;
import ootie.message.MessageHelper;
import ootie.model.metadata.AutoPingMetadataManager;
import ootie.model.metadata.AutoPingMetadataManager.AutoPing;
// import ootie.settings.users.UserSettings;
// import ootie.settings.users.UserSettingsManager;
import ootie.spring.service.deploy.ActiveLeaseService;

@UtilityClass
public class AutoPingCron {

    private static final long ONE_HOUR_IN_MILLISECONDS = Duration.ofHours(1).toMillis();
    private static final long TEN_MINUTES_IN_MILLISECONDS =
            Duration.ofMinutes(10).toMillis();
    private static final long REPLACEMENT_REMINDER_AFTER_HOURS = 120;
    private static final int DEFAULT_NUMBER_OF_HOURS_BETWEEN_PINGS = 8;
    private static final int PING_NUMBER_TO_GIVE_UP_ON = 50;

    public static void register() {
        CronManager.schedulePeriodically(AutoPingCron.class, AutoPingCron::autoPingGames, 5, 10, TimeUnit.MINUTES);
    }

    private static void autoPingGames() {
        if (!ActiveLeaseService.shouldCurrentProcessRunScheduledWork()) return;
        BotLogger.logCron("Running AutoPingCron.");

        removeEndedGamesFromAutoPingMetadata();

        Map<String, AutoPing> autoPingsByGameName = AutoPingMetadataManager.getAllAutoPings();
        List<ManagedGame> gamesToCheck = GameManager.getManagedGames().stream()
                .filter(managedGame -> isDueForAutoPingCheck(managedGame, autoPingsByGameName.keySet()))
                .toList();
        for (ManagedGame managedGame : gamesToCheck) {
            Game game = managedGame.getGame();
            if (game == null) continue;
            autoPingGame(game, autoPingsByGameName.get(game.getName()));
        }

        BotLogger.logCron("Finished AutoPingCron.");
    }

    static boolean isDueForAutoPingCheck(ManagedGame managedGame, Set<String> gamesWithAutoPing) {
        return !managedGame.isHasEnded() && gamesWithAutoPing.contains(managedGame.getName());
    }

    private static void removeEndedGamesFromAutoPingMetadata() {
        List<String> endedGames = GameManager.getManagedGames().stream()
                .filter(ManagedGame::isHasEnded)
                .map(ManagedGame::getName)
                .toList();
        AutoPingMetadataManager.remove(endedGames);
    }

    private static void autoPingGame(Game game, AutoPing latestAutoPing) {
        try {
            handleAutoPing(game, latestAutoPing);
        } catch (Exception e) {
            BotLogger.error(new LogOrigin(game), "AutoPing failed for game: " + game.getName(), e);
        }
    }

    private static void handleAutoPing(Game game, AutoPing latestAutoPing) {
        if (latestAutoPing == null) {
            return;
        }

        long milliSinceLastPing = System.currentTimeMillis() - latestAutoPing.lastPingTimeEpochMilliseconds();

        Player player = game.getActivePlayer();
        if (player == null) {
            return;
        }

        int spacer = getPingIntervalInHours(game);
        if (spacer == 0) {
            return;
        }

        int pingNumber = latestAutoPing.pingCount() + 1;
        if (pingNumber > PING_NUMBER_TO_GIVE_UP_ON) {
            return;
        }

        boolean quickPing = latestAutoPing.quickPing();
        if (!hoursHavePassed(milliSinceLastPing, spacer) && !(quickPing && tenMinutesHavePassed(milliSinceLastPing))) {
            return;
        }

        pingPlayer(game, player, pingNumber, milliSinceLastPing, quickPing);
        AutoPingMetadataManager.addPing(game.getName());
    }

    private static boolean hoursHavePassed(long milliSinceLastPing, int numberOfHours) {
        return milliSinceLastPing >= ONE_HOUR_IN_MILLISECONDS * numberOfHours;
    }

    private static boolean tenMinutesHavePassed(long milliSinceLastPing) {
        return milliSinceLastPing >= TEN_MINUTES_IN_MILLISECONDS;
    }

    private static void pingPlayer(
            Game game, Player player, int pingNumber, long milliSinceLastPing, boolean quickPing) {
        pingPlayer(game, player, pingNumber, milliSinceLastPing, quickPing, true);
    }

    private static void pingPlayer(
            Game game,
            Player player,
            int pingNumber,
            long milliSinceLastPing,
            boolean quickPing,
            boolean offerPingDisable) {

        MessageChannel gameChannel = player.getActionsChannel();
        if (gameChannel == null) {
            return;
        }
        MessageHelper.sendMessageToChannel(gameChannel, player.getPing() + "This is a reminder that it is your turn");
    }

    private static int getPingIntervalInHours(Game game) {
        int personalPingInterval = 12;
        int gamePingInterval = 12;
        int pingIntervalInHours = DEFAULT_NUMBER_OF_HOURS_BETWEEN_PINGS;
        if (personalPingInterval > 0 && gamePingInterval > 0) {
            pingIntervalInHours = Math.min(personalPingInterval, gamePingInterval);
        } else if (personalPingInterval > 0) {
            pingIntervalInHours = personalPingInterval;
        } else if (gamePingInterval > 0) {
            pingIntervalInHours = gamePingInterval;
        }
        return pingIntervalInHours;
    }
}
