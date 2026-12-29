package ootie.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

@Data
public class MissionModel implements ModelInterface {

    private String id;
    private String name;
    private String code;
    private String realm;
    private int prestige;
    private String goal;
    private String effect;
    private List<String> prerequisiteMissions = new ArrayList<>();
    private List<String> unlocks = new ArrayList<>();
    private String source;
    private boolean startingMission;

    @Override
    public boolean isValid() {
        return id != null && name != null && code != null && realm != null;
    }

    @Override
    public String getAlias() {
        return id;
    }
}
