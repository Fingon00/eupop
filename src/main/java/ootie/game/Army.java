package ootie.game;

import lombok.Data;

@Data
public class Army {
    private String location;
    private int infantry;
    private int mercenaryInfantry;
    private int alliedInfantry;
    private int cavalry;
    private int mercenaryCavalry;
    private int alliedCavalry;
    private int artillery;
    private int mercenaryArtillery;
    private int alliedArtillery;
    private String leader;
    private boolean leaderWounded;
}
