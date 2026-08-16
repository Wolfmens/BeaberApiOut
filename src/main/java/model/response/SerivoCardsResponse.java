package model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SerivoCardsResponse(@JsonProperty("Data") Data data) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Data(@JsonProperty("Rows") List<List<String>> rows){}
}
