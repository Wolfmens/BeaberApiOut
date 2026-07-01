package model.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record SerivoBalanceResponse(@JsonProperty("Data") SerivoCardsResponse.Data data) {
    public record Data(@JsonProperty("Rows") List<List<String>> rows) {
    }
}
