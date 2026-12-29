package ootie.image;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import ootie.ResourceHelper;
import ootie.json.JsonMapperManager;
import ootie.logging.BotLogger;
import ootie.model.ActionCardModel;
import ootie.model.AreaModel;
import ootie.model.BotCardModel;
import ootie.model.CharacterModel;
import ootie.model.EventModel;
import ootie.model.IdeaModel;
import ootie.model.MilestoneModel;
import ootie.model.MissionModel;
import ootie.model.ModelInterface;
import ootie.model.PowerStruggleModel;
import ootie.model.ProvinceModel;
import ootie.model.RealmModel;
import ootie.model.ScenarioModel;
import ootie.model.SeazoneModel;
import ootie.model.SetupCardModel;
import ootie.model.SourceModel;
import ootie.model.TradeCardModel;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

@UtilityClass
public class Mapper {

    private static final Map<String, EventModel> events = new HashMap<>();
    private static final Map<String, SourceModel> sources = new HashMap<>();
    private static final Map<String, ProvinceModel> provinces = new HashMap<>();
    private static final Map<String, MilestoneModel> milestones = new HashMap<>();
    private static final Map<String, AreaModel> areas = new HashMap<>();
    private static final Map<String, PowerStruggleModel> powerStruggles = new HashMap<>();
    private static final Map<String, CharacterModel> characters = new HashMap<>();
    private static final Map<String, ActionCardModel> actionCards = new HashMap<>();
    private static final Map<String, IdeaModel> ideas = new HashMap<>();
    private static final Map<String, MissionModel> missions = new HashMap<>();
    private static final Map<String, SetupCardModel> setupCards = new HashMap<>();
    private static final Map<String, TradeCardModel> tradeCards = new HashMap<>();
    private static final Map<String, BotCardModel> botCards = new HashMap<>();
    private static final Map<String, ScenarioModel> scenarios = new HashMap<>();
    private static final Map<String, SeazoneModel> seazones = new HashMap<>();
    private static final Map<String, RealmModel> realms = new HashMap<>();

    private static final JsonMapper jsonMapper =
            JsonMapperManager.basic().rebuild().build();

    public static void init() {
        try {
            loadData();
        } catch (Exception e) {
            BotLogger.error("Could not load data", e);
        }
    }

    static void loadData() throws Exception {
        importJsonObjectsFromFolder("events", events, EventModel.class);
        importJsonObjectsFromFolder("sources", sources, SourceModel.class);
        importJsonObjectsFromFolder("provinces", provinces, ProvinceModel.class);
        importJsonObjectsFromFolder("milestones", milestones, MilestoneModel.class);
        importJsonObjectsFromFolder("areas", areas, AreaModel.class);
        importJsonObjectsFromFolder("characters", characters, CharacterModel.class);
        importJsonObjectsFromFolder("actioncards", actionCards, ActionCardModel.class);
        importJsonObjectsFromFolder("ideas", ideas, IdeaModel.class);
        importJsonObjectsFromFolder("missions", missions, MissionModel.class);
        importJsonObjectsFromFolder("setupcards", setupCards, SetupCardModel.class);
        importJsonObjectsFromFolder("tradecards", tradeCards, TradeCardModel.class);
        importJsonObjectsFromFolder("powerstruggles", powerStruggles, PowerStruggleModel.class);
        importJsonObjectsFromFolder("botcards", botCards, BotCardModel.class);
        importJsonObjectsFromFolder("scenarios", scenarios, ScenarioModel.class);
        importJsonObjectsFromFolder("seazones", seazones, SeazoneModel.class);
        importJsonObjectsFromFolder("realms", realms, RealmModel.class);
    }

    public static boolean isValidEvent(String eventID) {
        return events.containsKey(eventID);
    }

    public static Map<String, EventModel> getEvents() {
        return new HashMap<>(events);
    }

    public static Map<String, BotCardModel> getBotCards() {
        return new HashMap<>(botCards);
    }

    public static Map<String, SeazoneModel> getSeazones() {
        return new HashMap<>(seazones);
    }

    public static Map<String, ScenarioModel> getScenarios() {
        return new HashMap<>(scenarios);
    }

    public static Map<String, RealmModel> getRealms() {
        return new HashMap<>(realms);
    }

    public static Map<String, ProvinceModel> getProvinces() {
        return new HashMap<>(provinces);
    }

    public static Map<String, MilestoneModel> getMilestones() {
        return new HashMap<>(milestones);
    }

    public static Map<String, SetupCardModel> getSetupCards() {
        return new HashMap<>(setupCards);
    }

    public static Map<String, PowerStruggleModel> getPowerStruggles() {
        return new HashMap<>(powerStruggles);
    }

    public static Map<String, TradeCardModel> getTradeCards() {
        return new HashMap<>(tradeCards);
    }

    public static Map<String, IdeaModel> getIdeas() {
        return new HashMap<>(ideas);
    }

    public static Map<String, MissionModel> getMissions() {
        return new HashMap<>(missions);
    }

    public static Map<String, AreaModel> getAreas() {
        return new HashMap<>(areas);
    }

    public static Map<String, CharacterModel> getCharacters() {
        return new HashMap<>(characters);
    }

    public static Map<String, ActionCardModel> getActionCards() {
        return new HashMap<>(actionCards);
    }

    public static EventModel getEvent(String eventID) {
        return events.get(eventID);
    }

    private static <T extends ModelInterface> void importJsonObjects(
            String jsonFileName, Map<String, T> objectMap, Class<T> target) throws Exception {
        List<T> allObjects = new ArrayList<>();
        String filePath = ResourceHelper.getInstance().getDataFile(jsonFileName);
        JavaType type = jsonMapper.getTypeFactory().constructCollectionType(ArrayList.class, target);

        if (filePath != null) {
            try {
                InputStream input = new FileInputStream(filePath);
                allObjects = jsonMapper.readValue(input, type);
            } catch (Exception e) {
                BotLogger.error("Could not import JSON Objects from file: " + jsonFileName, e);
                throw e;
            }
        }

        List<String> badObjects = new ArrayList<>();
        for (T obj : allObjects) {
            if (objectMap.containsKey(obj.getAlias())) { // duplicate found
                BotLogger.warning("Duplicate **" + target.getSimpleName() + "** found: " + obj.getAlias());
            }
            objectMap.put(obj.getAlias(), obj);
            if (!obj.isValid()) {
                badObjects.add(obj.getAlias());
            }
        }
        if (!badObjects.isEmpty())
            BotLogger.warning("The following **" + target.getSimpleName() + "** are improperly formatted:\n> "
                    + String.join("\n> ", badObjects));
    }

    private static <T extends ModelInterface> void importJsonObjectsFromFolder(
            String jsonFolderName, Map<String, T> objectMap, Class<T> target) {
        String folderPath = ResourceHelper.getInstance().getDataFolder(jsonFolderName);
        // Added to prevent duplicates when running Mapper.init() over and over with ModelTest classes
        objectMap.clear();

        File folder = new File(folderPath);
        File[] listOfFiles = folder.listFiles();
        for (File file : listOfFiles) {
            if (!file.isFile() || !file.getName().endsWith(".json")) {
                continue;
            }
            try {
                importJsonObjects(jsonFolderName + File.separator + file.getName(), objectMap, target);
            } catch (Exception e) {
                BotLogger.error("Could not import JSON Objects from file: " + jsonFolderName + "/" + file.getName(), e);
            }
        }
    }
}
