package ootie.discord.buttons.handlers.game;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import lombok.experimental.UtilityClass;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import ootie.discord.routing.ButtonHandler;
import ootie.game.Game;
import ootie.game.Player;
import ootie.game.persistence.GameManager;
import ootie.helpers.Constants;
import ootie.helpers.Helper;
import ootie.helpers.Storage;
import ootie.logging.BotLogger;
import ootie.logging.LogOrigin;
import ootie.message.MessageHelper;
import org.apache.commons.lang3.function.Consumers;

@UtilityClass
class UndoButtonHandler {

    @ButtonHandler(value = "ultimateUndo_", save = false)
    public static void ultimateUndo_(ButtonInteractionEvent event, Game game, Player player, String buttonID) {
        if (!game.getSavedButtons().isEmpty()) {
            String buttonString = game.getSavedButtons().getFirst();
            String colorOrFaction = buttonString.split(";")[0];
            Player p = game.getPlayerByRealmOrColor(colorOrFaction);
            if (p != null && player != p && !"null".equals(colorOrFaction)) {
                // if the last button was pressed by a non-faction player, allow anyone to undo
                // it
                String msg = "You can't undo other people's button presses with this button.";
                MessageHelper.sendMessageToChannel(event.getChannel(), msg);
                return;
            }
        }

        String highestNumBefore = buttonID.split("_")[1];
        Path gameUndoDirectory = Storage.getGameUndoDirectory(game.getName());
        String gameName = game.getName();
        String gameNameForUndoStart = gameName + "_";

        List<Integer> numbers = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(gameUndoDirectory, gameNameForUndoStart + "*")) {
            for (Path filePath : stream) {
                String fileName = filePath.getFileName()
                        .toString()
                        .replace(gameNameForUndoStart, "")
                        .replace(Constants.TXT, "");
                numbers.add(Integer.parseInt(fileName));
            }
        } catch (IOException e) {
            BotLogger.error(new LogOrigin(event), "Error while reading game undo directory: " + gameUndoDirectory, e);
        }

        int maxNumber = numbers.isEmpty()
                ? 0
                : numbers.stream().mapToInt(value -> value).max().orElseThrow(NoSuchElementException::new);

        if (highestNumBefore.equalsIgnoreCase(String.valueOf(maxNumber - 1))
                || highestNumBefore.equalsIgnoreCase(String.valueOf(maxNumber + 1))) {
            Helper.deleteButtons(event);
        }

        Game undo = GameManager.undo(game);
        if (undo == null) {
            event.getHook()
                    .sendMessage("Could not undo.")
                    .setEphemeral(true)
                    .queue(Consumers.nop(), BotLogger::catchRestError);
            return;
        }

        StringBuilder msg = new StringBuilder("Successfully undid something.");
        List<ThreadChannel> threadChannels = game.getMainGameChannel().getThreadChannels();
        for (ThreadChannel threadChannel_ : threadChannels) {
            if (threadChannel_.getName().equals(game.getName() + "-undo-log")) {
                msg.append(": ").append(threadChannel_.getJumpUrl());
                break;
            }
        }
        event.getHook().sendMessage(msg + ".").setEphemeral(true).queue(Consumers.nop(), BotLogger::catchRestError);
    }
}
