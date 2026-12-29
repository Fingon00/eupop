package ootie.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GameProperties {
    // Game metadata

    // Discord Snowflakes
    private String activePlayerID;
    private String launchPostThreadID;
    private String savedChannelID;
    private String name;
    private String scenario;
    private boolean hasEnded;
    private boolean usesDefyingDestiny;
    // Decks
    private List<String> diplomaticActionCardDeck = new ArrayList<>();
    private List<String> militaryActionCardDeck = new ArrayList<>();
    private List<String> administrativeActionCardDeck = new ArrayList<>();

    private List<String> diplomaticActionCardDeckDiscard = new ArrayList<>();
    private List<String> militaryActionCardDeckDiscard = new ArrayList<>();
    private List<String> administrativeActionCardDeckDiscard = new ArrayList<>();

    private List<String> diplomaticIdeas = new ArrayList<>();
    private List<String> militaryIdeas = new ArrayList<>();
    private List<String> administrativeIdeas = new ArrayList<>();

    private List<String> tradeDeck = new ArrayList<>();
    private List<String> tradeDeckDiscard = new ArrayList<>();
    private List<String> economicMilestones = new ArrayList<>();
    private List<String> expansionMilestones = new ArrayList<>();
    private List<String> politicalMilestones = new ArrayList<>();
    private List<String> warfareMilestones = new ArrayList<>();
    private List<String> eventDeck = new ArrayList<>();
    private List<String> eventDeckForCurrentAge = new ArrayList<>();
    private List<String> powerStruggleDeck = new ArrayList<>();
    private List<String> nonRomaCardinals = new ArrayList<>();
    private List<String> passedPlayerOrder = new ArrayList<>();
    private List<String> playerOrder = new ArrayList<>();
    private List<String> rebels = new ArrayList<>();
    private List<String> rebelOccupiedProvinces = new ArrayList<>();
    private List<String> devastatedAreas = new ArrayList<>();
    private List<String> pirates = new ArrayList<>();
    private List<String> passOrder = new ArrayList<>();
    private String romaCardinal;
    private String emperorer;
    private String crusadeTokenArea;
    private String phaseOfGame;
    String guildID;
    private String hreReligion;
    private int imperialAuthority = 3;
    private int imperialManpower = 0;
    private List<String> revealedEventCards = new ArrayList<>();
    private List<String> unrevealedEventCards = new ArrayList<>();

    private int age = 1;
    private Map<String, String> convertedAreas = new HashMap<>();
    // private Map<String, Integer> discardActionCards = new LinkedHashMap<>();
    // private Set<String> playedActionCards = new LinkedHashSet<>();

    // Stored Values
    private Map<String, String> storedValues = new HashMap<>();

    public String getStoredValue(String key) {
        if (storedValues.get(key) != null) {
            return storedValues.get(key);
        } else {
            return "";
        }
    }

    public void setStoredValue(String key, String value) {
        storedValues.put(key, value);
    }

    private Map<String, String> storedAreaReligions = new HashMap<>();

    // Misc Helpers
    public String getID() {
        return name;
    }
}
