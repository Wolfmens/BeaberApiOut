package client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import model.response.SerivoBalanceResponse;
import model.response.SerivoCardsResponse;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.Logger;

public class ServioClient {


    private static final Logger logger = Logger.getLogger(ServioClient.class.getName());
    private final HttpClient servioWebClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

//    private final String baserServioUrl = "http://192.168.0.86:44301/BaseAPI/1_0/";
    private final String baserServioUrl = AppProperties.baseServioUrl + "/BaseAPI/1_0/";
    private final String nowDateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy%20H:mm:ss").format(LocalDateTime.now());

    public SerivoCardsResponse cardsMethod() {
        logger.info("Cards request to Servio ");
        String cardsMetgodName = "Cards";
        String servioFullUrl = baserServioUrl + cardsMetgodName + "?Changed=" + nowDateTime;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(servioFullUrl))
                .GET()
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = sendReq(req);
        if (!String.valueOf(resp.statusCode()).startsWith("2")) {
            throw new RuntimeException(String.format("Error request to Servio: resp: %s", resp));
        }

        try {
            return objectMapper.readValue(resp.body(), SerivoCardsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    public SerivoBalanceResponse balancesLimitsOfflineMethod() {
        logger.info("BalancesLimitsOffline request to Servio ");
        String balancesMetgodName = "BalancesLimitsOffline";
        String servioFullUrl = baserServioUrl + balancesMetgodName + "?Changed=" + nowDateTime;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(servioFullUrl))
                .GET()
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp = sendReq(req);
        if (!String.valueOf(resp.statusCode()).startsWith("2")) {
            throw new RuntimeException(String.format("Error request to Servio: resp: %s", resp));
        }

        try {
            return objectMapper.readValue(resp.body(), SerivoBalanceResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private HttpResponse<String> sendReq(HttpRequest request) {
        try {
            return servioWebClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

}
