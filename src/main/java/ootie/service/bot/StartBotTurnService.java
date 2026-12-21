package ootie.service.bot;

import java.awt.image.BufferedImage;
import java.util.List;
import lombok.experimental.UtilityClass;
import net.dv8tion.jda.api.utils.FileUpload;
import ootie.ResourceHelper;
import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.image.ImageHelper;
import ootie.image.Mapper;
import ootie.message.MessageHelper;
import ootie.model.AreaModel;
import ootie.model.BotCardModel;
import ootie.service.image.FileUploadService;
import ootie.service.turn.PassService;
import ootie.service.turn.TurnEndService;

@UtilityClass
public class StartBotTurnService {

    public static boolean isBotUnderAttack(Player bot, Game game) {
        if (bot.getRebelSiegedProvinces().size() > 0) {
            return true;
        }
        for (String realm : bot.getAtWarWith()) {
            Player opponent = game.getPlayerByRealmOrColor(realm);
            for (String province : opponent.getOccupiedProvinces()) {
                if (bot.getAllProvinces(true).contains(province)) {
                    return true;
                }
            }
        }
        for (String province : bot.getAllProvinces(false)) {
            AreaModel area = Helper.getAreaByProvince(province);
            List<String> realmsInArea = game.getRealmsWithUnitsInArea(area.getID());
            if (realmsInArea.contains("rebel")) {
                return true;
            }
            for (String realm : bot.getAtWarWith()) {
                if (realmsInArea.contains(realm)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void startBotTurn(Player bot, Game game) {
        boolean canTakeMoreTurns = game.canPlayerTakeANormalTurn(bot);
        if (!canTakeMoreTurns || bot.getBotPower() == 0) {
            botEventNode(bot, game);
        } else {
            boolean botIsUnderAttack = isBotUnderAttack(bot, game);
            if (botIsUnderAttack) {
                bot.spendBotPower(1);
                BotDefendAction.resolveDefendAction(bot, game);
                return;
            } else {
                boolean botCanSiege = BotSiegeActionService.canBotSiegeHere(bot, game);
                if (botCanSiege) {
                    BotSiegeActionService.siegeAction(bot, game);
                } else {
                    if (bot.getBotPower() > 2 && bot.getColonists() > 0) {
                        BotColonizeActionService.colonizeAction(bot, game);
                        bot.spendBotPower(2);
                    } else {
                        if (bot.getSpentBotPower() > bot.getBotPower()) {
                            if (!bot.getAtWarWith().isEmpty() && bot.getBotPower() > 3) {
                                botCardNode(bot, game);
                            } else {
                                botEventNode(bot, game);
                            }
                        } else {
                            botCardNode(bot, game);
                        }
                    }
                }
            }
        }
    }

    public static FileUpload getACImage(String ac) {
        BufferedImage cardImage = ImageHelper.read(ResourceHelper.getInstance().getCharacterFile(ac));
        FileUpload fileUpload = FileUploadService.createFileUpload(cardImage, "ac");
        return fileUpload;
    }

    public static void botCardNode(Player bot, Game game) {
        if (bot.getBotDeck().isEmpty()) {
            bot.spendBotPower(1);
            bot.scorePrestige(1, "not having any bot cards left and spending 1 bot power.");
            TurnEndService.endTurn(bot, game);
        } else {
            BotCardModel botCard = Mapper.getBotCards().get(bot.drawBotCard());
            int spentPower = Math.min(bot.getBotPower(), botCard.getBotPower());
            bot.spendBotPower(spentPower);
            if (!botCard.getActionCard().isEmpty()) {
                switch (botCard.getActionCard()) {
                    case "Military" -> {
                        String militaryActionCard =
                                game.getMilitaryActionCardDeck().removeFirst();
                        game.getMilitaryActionCardDeckDiscard().add(militaryActionCard);
                        MessageHelper.sendMessageToChannel(
                                game.getMainGameChannel(),
                                bot.getRepresentation() + " has drawn a Military Action Card: " + militaryActionCard,
                                getACImage(militaryActionCard));
                    }
                    case "Diplomatic" -> {
                        String diplomacyActionCard =
                                game.getDiplomaticActionCardDeck().removeFirst();
                        game.getDiplomaticActionCardDeckDiscard().add(diplomacyActionCard);
                        MessageHelper.sendMessageToChannel(
                                game.getMainGameChannel(),
                                bot.getRepresentation() + " has drawn a Diplomatic Action Card: " + diplomacyActionCard,
                                getACImage(diplomacyActionCard));
                    }
                    case "Administrative" -> {
                        String administrativeActionCard =
                                game.getAdministrativeActionCardDeck().removeFirst();
                        game.getAdministrativeActionCardDeckDiscard().add(administrativeActionCard);
                        MessageHelper.sendMessageToChannel(
                                game.getMainGameChannel(),
                                bot.getRepresentation() + " has drawn an Administrative Action Card: "
                                        + administrativeActionCard,
                                getACImage(administrativeActionCard));
                    }
                }
            }
            if (!botCard.getWarAction().isEmpty() && !bot.getAtWarWith().isEmpty()) {
                boolean worked = doActionOfBotCard(bot, game, botCard.getWarAction());
                if (worked) {
                    TurnEndService.endTurn(bot, game);
                } else {
                    firstActionOfCardNode(bot, game, botCard, spentPower);
                }
            } else {
                firstActionOfCardNode(bot, game, botCard, spentPower);
            }
        }
    }

    public static boolean doActionOfBotCard(Player bot, Game game, String action) {
        switch (action) {
            case "Event" -> {
                return BotEventActionService.eventAction(bot, game);
            }
            case "Military" -> {
                return BotMilitaryActionService.militaryAction(bot, game);
            }
            case "Diplomacy" -> {
                return BotDiplomacyActionService.diplomacyAction(bot, game);
            }
            case "Naval" -> {
                return BotNavalActionService.navalAction(bot, game);
            }
            case "Explore" -> {
                return BotExploreActionService.exploreAction(bot, game);
            }
            case "Colonize" -> {
                return BotColonizeActionService.colonizeAction(bot, game);
            }
            case "Unrest" -> {
                return BotUnrestActionService.unrestAction(bot, game);
            }
            case "Spy" -> {
                return BotSpyActionService.spyAction(bot, game);
            }
            case "Papal Curia" -> {
                return BotPapalCuriaActionService.papalCuriaAction(bot, game);
            }
            case "Convert" -> {
                return BotConvertActionService.convertAction(bot, game);
            }
            case "Focus (Pol.)" -> {
                return BotFocusActionService.focusAction(bot, game, "Politics");
            }
            case "Focus (War.)" -> {
                return BotFocusActionService.focusAction(bot, game, "Warfare");
            }
            case "Focus (Eco.)" -> {
                return BotFocusActionService.focusAction(bot, game, "Economic");
            }
            case "Focus (Exp.)" -> {
                return BotFocusActionService.focusAction(bot, game, "Expansion");
            }
        }

        return false;
    }

    public static void firstActionOfCardNode(Player bot, Game game, BotCardModel botCard, int spentPower) {
        boolean worked = doActionOfBotCard(bot, game, botCard.getAction1());
        if (!worked) {
            if (!botCard.getAction2().isEmpty()) {
                worked = doActionOfBotCard(bot, game, botCard.getAction2());
                if (!worked) {
                    bot.scorePrestige(
                            spentPower,
                            "being unable to resolve any of the actions on the card and spending " + spentPower
                                    + " bot power.");
                }
            } else {
                bot.scorePrestige(
                        spentPower,
                        "being unable to resolve any of the actions on the card and spending " + spentPower
                                + " bot power.");
            }
        }
        TurnEndService.endTurn(bot, game);
    }

    public static void botEventNode(Player bot, Game game) {
        if (bot.isUsedEvent()) {
            PassService.pass(bot, game);
        } else {
            BotEventActionService.eventAction(bot, game);
        }
    }
}
