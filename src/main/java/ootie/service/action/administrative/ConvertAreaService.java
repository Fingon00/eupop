package ootie.service.action.administrative;

import java.util.ArrayList;
import java.util.List;

import ootie.game.Game;
import ootie.game.Player;
import ootie.helpers.Helper;
import ootie.model.AreaModel;

public class ConvertAreaService {

    public static List<String> getAreasToConvert(Player player, Game game){
        List<String> areas = new ArrayList<>();
        for(String province : player.getAllProvinces()){
            AreaModel areaM = Helper.getAreaByProvince(province);
            if(areaM != null){
                String aiD = areaM.getID();
                if(areas.contains(aiD)){
                    continue;
                }
                String areaReligion = areaM.getStartingReligion1444();
                if(game.getConvertedAreas().containsKey(aiD)){
                    areaReligion = game.getConvertedAreas().get(aiD);
                }
                if(player.getStateReligion().equalsIgnoreCase(areaReligion)){
                    continue;
                }
                boolean allControlled = true;
                for(String prov : areaM.getProvinces()){
                    if(player.getAllProvinces().contains(prov)){
                        continue;
                    }
                }
                if(allControlled){
                    areas.add(aiD);
                }
            }
        }
        return areas;
    }
    
}
