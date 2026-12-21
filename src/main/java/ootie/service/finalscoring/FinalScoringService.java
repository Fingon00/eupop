package ootie.service.finalscoring;

import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.message.MessageHelper;

public class FinalScoringService {
    public static void doFinalScoring(Game game) {
        for (Player p : game.getGamePlayers()) {
            int score = 0;
            score += p.getCoredAreas().size();
            score += 2 * p.getStability();
            score += p.getAlliances().size() * 2;
            score += p.getRoyalMarriages().size();
            score += Helper.getBaseTaxOfRealm(game, p.getRealm());
            score += (p.getVassalProvinces().size() + 1) / 2;
            if (game.getPapalController() == p) {
                for (Player p2 : game.getGamePlayers()) {
                    if (p2.getStateReligion().equalsIgnoreCase("Catholic")
                            || p2.getStateReligion().equalsIgnoreCase("Counter-Reformed")) {
                        score++;
                    }
                }
            }
            if (game.getEmperorer().equalsIgnoreCase(p.getRealm())) {
                score += game.getImperialAuthority();
            }
            score -= p.getLoans();
            p.scorePrestige(score, "final scoring.");
        }

        Player winner = game.getWinner();
        if (winner != null) {
            MessageHelper.sendMessageToChannel(
                    game.getActionsChannel(),
                    winner.getRepresentation() + " has won the game with " + winner.getPrestige()
                            + " prestige! Congratz to them!");
        } else {
            MessageHelper.sendMessageToChannel(
                    game.getActionsChannel(),
                    "Two or more players have the same prestige, monarch power, and ducats, and thus share the victory!");
        }
    }
}
