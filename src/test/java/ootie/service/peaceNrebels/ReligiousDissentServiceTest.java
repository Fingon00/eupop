package ootie.service.peaceNrebels;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import ootie.game.Game;
import ootie.game.Player;
import ootie.image.Mapper;
import ootie.model.AreaModel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ReligiousDissentServiceTest {

    @BeforeAll
    static void initializeMapper() {
        Mapper.init();
    }

    @Test
    void catholicAndCounterReformedAreasDoNotCauseReligiousDissent() {
        AreaModel catholicArea = Mapper.getAreas().values().stream()
                .filter(area -> "Catholic".equalsIgnoreCase(area.getStartingReligion1444()))
                .findFirst()
                .orElseThrow();
        Game game = new Game();
        game.getConvertedAreas().put(catholicArea.getId(), "Counter-Reformed");
        Player player = new Player(game);
        player.setRealm("TestRealm");
        player.setStateReligion("Catholic");
        player.getSmallProvinces().add(catholicArea.getProvinces().getFirst());
        game.getPlayers().put(player.getRealm(), player);

        ReligiousDissentService.religiousDissent(game);

        assertTrue(player.getUnrestProvinces().isEmpty());
    }

    @Test
    void botGetsAtMostOneReligiousDissentUnrestAndPrefersAlphabeticalSmallProvince() {
        AreaModel dissentArea = Mapper.getAreas().values().stream()
                .filter(area -> area.getProvinces().size() >= 3)
                .filter(area -> !"Catholic".equalsIgnoreCase(area.getStartingReligion1444()))
                .filter(area -> !"Counter-Reformed".equalsIgnoreCase(area.getStartingReligion1444()))
                .findFirst()
                .orElseThrow();
        List<String> provinces = dissentArea.getProvinces().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        Game game = new Game();
        Player bot = new Player(game);
        bot.setRealm("TestBot");
        bot.setBot(true);
        bot.setStateReligion("Catholic");
        bot.getSmallProvinces().addAll(List.of(provinces.get(1), provinces.get(0)));
        bot.getLargeProvinces().add(provinces.get(2));
        game.getPlayers().put(bot.getRealm(), bot);

        ReligiousDissentService.religiousDissent(game);

        assertEquals(List.of(provinces.get(0)), bot.getUnrestProvinces());
    }
}
