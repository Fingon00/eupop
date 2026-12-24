package ootie.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import ootie.model.Source.ComponentSource;

@Data
public class ProvinceModel implements ModelInterface, EmbeddableModel {

    private String province;
    private int x;
    private int y;
    private String realm1444;
    private Integer territoryNumber;
    private String realm1618;
    private boolean capital;

    @JsonProperty("isLarge1444")
    private boolean large1444;

    @JsonProperty("isLarge1618")
    private boolean large1618;

    @JsonProperty("hasPort")
    private boolean port;

    @JsonProperty("isGoldProvince")
    private boolean goldProvince;

    @JsonProperty("isIslandProvince")
    private boolean islandProvince;

    private ComponentSource source = ComponentSource.base;

    public boolean isLarge() {
        return large1444;
    }

    @Override
    public boolean isValid() {
        return province != null;
    }

    @Override
    public String getAlias() {
        return province;
    }

    public MessageEmbed getRepresentationEmbed() {
        return getRepresentationEmbed(false);
    }

    public MessageEmbed getRepresentationEmbed(boolean includeID) {
        EmbedBuilder eb = new EmbedBuilder();
        return eb.build();
    }

    public String getNameRepresentation() {
        String eventName = province;

        StringBuilder sb = new StringBuilder();
        sb.append("").append(eventName);

        return sb.toString();
    }

    public String getRepresentation() {
        String eventName = province;

        StringBuilder sb = new StringBuilder();
        sb.append("").append(eventName);

        return sb.toString();
    }

    @Override
    public boolean search(String searchString) {
        return province.contains(searchString);
    }

    @Override
    public String getAutoCompleteName() {
        return province;
    }
}
