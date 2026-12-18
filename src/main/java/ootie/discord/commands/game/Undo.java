package ootie.discord.commands.game;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import ootie.discord.commands.GameStateSubcommand;
import ootie.game.Game;
import ootie.game.persistence.GameManager;
import ootie.helpers.Constants;
import ootie.message.MessageHelper;
import ootie.service.game.GameUndoNameService;

class Undo extends GameStateSubcommand {

    public Undo() {
        super(Constants.UNDO, "Undo the last action", false, false);
        addOptions(new OptionData(
                        OptionType.STRING,
                        Constants.UNDO_OPTION,
                        "This command and every command after it will be undone")
                .setRequired(true)
                .setAutoComplete(true));
    }

    @Override
    public void execute(SlashCommandInteractionEvent event) {
        Game game = getGame();
        String gameName = game.getName();
        if (!event.getChannel().getName().startsWith(gameName + "-")) {
            MessageHelper.replyToMessage(event, "Undo must be executed in game channel only!");
            return;
        }
        String gameToUndoBackTo = event.getOption(Constants.UNDO_OPTION, null, OptionMapping::getAsString);
        if (gameToUndoBackTo == null || gameToUndoBackTo.isEmpty()) {
            MessageHelper.replyToMessage(event, "Must specify command to undo back to");
            return;
        }

        Integer targetUndoIndex = GameUndoNameService.getUndoNumberFromSelection(gameName, gameToUndoBackTo);
        if (targetUndoIndex == null) {
            MessageHelper.replyToMessage(event, "Undo failed - Parameter doesn't look right: " + gameToUndoBackTo);
            return;
        }
        targetUndoIndex--;

        if (GameManager.undo(game, targetUndoIndex) == null) {
            MessageHelper.replyToMessage(
                    event,
                    "Undo failed - that save no longer exists. Pick an entry from the current autocomplete list.");
        }
    }
}
