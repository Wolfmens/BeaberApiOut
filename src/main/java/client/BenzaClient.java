package client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import model.auth.AuthRequest;
import model.auth.AuthResponse;
import model.request.RequestTSCreate;
import model.request.RequestUserCreate;
import model.request.TsUpdateModel;
import model.request.UserUpdateModel;
import model.response.AllTsCompanyResponse;
import model.response.AllUsersCompanyResponse;
import model.response.TsCompanyResp;
import model.response.UserCompanyResp;
import model.response.UserTsResponse;
import org.apache.commons.lang3.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;

public class BenzaClient {

    private static final Logger logger = Logger.getLogger(BenzaClient.class.getName());
    private final HttpClient benzaWebClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Path tokenPath = Paths.get("..", "system.txt").toAbsolutePath();

    private final String baseBenzaUrl = AppProperties.baseBenzaUrl;
    private final String userName = AppProperties.username;
    private final String password = AppProperties.password;

    private List<UserCompanyResp> allUsersCompany;
    private List<TsCompanyResp> allTsCompany;

    public static SecretKeySpec getKeyFromString(String myKey) throws Exception {
        byte[] key = myKey.getBytes(StandardCharsets.UTF_8);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        key = sha.digest(key);
        key = Arrays.copyOf(key, 16); // 128 бит

        return new SecretKeySpec(key, "AES");
    }


    public UserTsResponse sendBenzaCreateNewUsers(RequestUserCreate requestUserCreate) {
        logger.info("Запрос в Benza сервис для для создания пользователей по параметрам: " + requestUserCreate);
        String existToken = token();

        String jsonReq = getReqJson(requestUserCreate);

        String fullURl = baseBenzaUrl + "/api/v1/users";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fullURl))
                .POST(HttpRequest.BodyPublishers.ofString(jsonReq))
                .header("Content-Type", "application/json")
                .header("Accept", "text/plain")
                .header("Authorization", "Bearer " + existToken)
                .build();

        HttpResponse<String> response = sendReq(request);
        if (String.valueOf(response.statusCode()).startsWith("4")) {
            val errorsNode = getErrors(response);
            for (JsonNode jsonNode : errorsNode) {
                val errorMessage = jsonNode.path("errorMessage").asText();
                if (errorMessage.contains("RFID уже существует")) {
                    return this.updateUser(requestUserCreate);
                }
            }
            throw new RuntimeException("При запросе создания пользователя возникла ошибка: " + response.body());
        }

        try {
            return objectMapper.readValue(response.body(), UserTsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    public UserTsResponse sendBenzaCreateNewTS(RequestTSCreate requestTSCreate) {
        logger.info("Запрос в Benza сервис для создания транспортов по параметрам: " + requestTSCreate);
        String existToken = token();

        String jsonReq = getReqJson(requestTSCreate);

        String fullURl = baseBenzaUrl + "/api/v1/transports";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(fullURl))
                .POST(HttpRequest.BodyPublishers.ofString(jsonReq))
                .header("Content-type", "application/json")
                .header("Accept", "text/plain")
                .header("Authorization", "Bearer " + existToken)
                .build();

        HttpResponse<String> resp = sendReq(req);
        if (String.valueOf(resp.statusCode()).startsWith("4")) {
            val errorsNode = getErrors(resp);
            for (JsonNode jsonNode : errorsNode) {
                val errorMessage = jsonNode.path("errorMessage").asText();
                if (errorMessage.contains("RFID уже существует")) {
                    return this.updateTs(requestTSCreate);
                }
            }
            throw new RuntimeException("При запросе создания пользователя возникла ошибка: " + resp.body());
        }

        try {
            return objectMapper.readValue(resp.body(), UserTsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private JsonNode getErrors(HttpResponse<String> resp) {
        try {
            return objectMapper.readTree(resp.body()).path("errors");
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private UserTsResponse updateTs(RequestTSCreate requestTSCreate) {
        logger.info("Запрос в Benza сервис для обновления транспорта по параметрам: " + requestTSCreate);
        String existToken = token();

        TsUpdateModel model = new TsUpdateModel(
                requestTSCreate.getName(),
                requestTSCreate.getNumber(),
                requestTSCreate.getModel(),
                requestTSCreate.getServiceDate()
        );

        String jsonReq = getReqJson(model);

        val tsCompanyResp = allTsCompany.stream().filter(it -> requestTSCreate.getRfidNumber().equals(it.rfidNumber())).findFirst()
                .orElseThrow(() -> new RuntimeException("ТС с данным rfid не найдет"));

        String fullURl = baseBenzaUrl + "/api/v1/transports/" + tsCompanyResp;

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(fullURl))
                .PUT(HttpRequest.BodyPublishers.ofString(jsonReq))
                .header("Content-type", "application/json")
                .header("Accept", "text/plain")
                .header("Authorization", "Bearer " + existToken)
                .build();

        HttpResponse<String> resp = sendReq(req);

        if (String.valueOf(resp.statusCode()).startsWith("4")) {
            throw new RuntimeException("При обновлении ТС возникла ошибка: " + resp.body());
        }

        try {
            return objectMapper.readValue(resp.body(), UserTsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private UserTsResponse updateUser(RequestUserCreate requestUserCreate) {
        logger.info("Запрос в Benza сервис для обновления пользователя по параметрам: " + requestUserCreate);
        String existToken = token();

        UserUpdateModel model = new UserUpdateModel(
                requestUserCreate.getLastName(),
                requestUserCreate.getFirstName(),
                requestUserCreate.getMiddleName(),
                requestUserCreate.getServiceDate(),
                requestUserCreate.getRoleId(),
                requestUserCreate.getIsTransportAuthorization()
        );

        val userCompanyResp = allUsersCompany.stream().filter(it -> requestUserCreate.getRfidNumber().equalsIgnoreCase(it.getRfidNumber())).findFirst()
                .orElseThrow(() -> new RuntimeException("Пользователь с данным rfid не найдет"));

        String jsonReq = getReqJson(model);

        String fullURl = baseBenzaUrl + "/api/v1/users/" + userCompanyResp.getId();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(fullURl))
                .PUT(HttpRequest.BodyPublishers.ofString(jsonReq))
                .header("Content-type", "application/json")
                .header("Accept", "text/plain")
                .header("Authorization", "Bearer " + existToken)
                .build();

        HttpResponse<String> resp = sendReq(req);

        if (String.valueOf(resp.statusCode()).startsWith("4")) {
            throw new RuntimeException("При обновлении пользователя возникла ошибка: " + resp.body());
        }

        try {
            return objectMapper.readValue(resp.body(), UserTsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }


    private <T> String getReqJson(T requestCreate) {
        try {
            return objectMapper.writeValueAsString(requestCreate);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private void writeNewToken(String existToken) {
        logger.info("Пишем новый токен в файл");
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(128);
            SecretKey key = getKeyFromString("BeaberKonstantinIgor");
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] encryptedToken = cipher.doFinal(existToken.getBytes());

            Path path = tokenPath;
            if (!path.toFile().exists()) {
                logger.info("Секрет файла не существует, создаем новый");
                Files.createFile(path);
            }
            Files.write(path, encryptedToken, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            logger.info("Запись в файл прошла успешно");
        } catch (Exception e) {
            logger.warning(e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private String getExistToken() {
        logger.info("Получение существующего токена");
        Path path = tokenPath;
        if (path.toFile().exists()) {
            logger.info("Файл с токеном существует");
            byte[] tokenExistBytes = null;
            try {
                tokenExistBytes = Files.readAllBytes(path);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            logger.info("Расшифровываю...");
            String decodedIt = decodeToken(tokenExistBytes);
            logger.info("Расшифровка прошла успешно");

            return getActualToken(decodedIt);
        }
        logger.info("Файл с токеном не существует");
        return StringUtils.EMPTY;
    }

    private String getActualToken(String decodedIt) {
        logger.info("Проверка токена на валидность");
        String fullUrl = baseBenzaUrl + "/api/v1/token/verify";

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(fullUrl))
                .header("Accept", "text/plain")
                .header("Authorization", "Bearer " + decodedIt)
                .GET()
                .build();

        HttpResponse<String> resp = sendReq(req);
        if (String.valueOf(resp.statusCode()).startsWith("4")) {
            logger.info("Токен не валидный, нужен новый");
            return StringUtils.EMPTY;
        }
        logger.info("Токен валиден, готов к работе");
        return decodedIt;
    }

    private String decodeToken(byte[] tokenExistBytes) {
        try {
            SecretKey key = getKeyFromString("BeaberKonstantinIgor");
            Cipher cipher = Cipher.getInstance("AES");
            cipher.init(Cipher.DECRYPT_MODE, key);

            return new String(cipher.doFinal(tokenExistBytes));
        } catch (Exception ex) {
            logger.warning(ex.getMessage());
            throw new RuntimeException(ex);
        }
    }

    private AuthResponse newTokenReq(AuthRequest authRequest) {
        logger.info("Запрос на получение нового логина");
        String jsonReq = null;
        try {
            jsonReq = objectMapper.writeValueAsString(authRequest);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        String fullUrl = baseBenzaUrl + "/api/v1/auth";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fullUrl))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonReq))
                .build();

        HttpResponse<String> resp = sendReq(request);
        logger.info("Ответ получен: " + resp.statusCode() + " " + resp.headers());
        if (String.valueOf(resp.statusCode()).startsWith("4")) {
            logger.info("Ошибка получения нового токена: " + resp.body());
            throw new RuntimeException();
        }
        try {
            return objectMapper.readValue(resp.body(), AuthResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    public UserTsResponse sendBenzaUpdateUserStatus(int userId) {
        logger.info("Запрос на блокировку пользорвателя: " + userId);
        String fullUrl = baseBenzaUrl + "/api/v1/users/" + userId + "/blocked";
        String existToken = token();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fullUrl))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + existToken)
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> resp = sendReq(request);

        try {
            return objectMapper.readValue(resp.body(), UserTsResponse.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

    }

    private HttpResponse<String> sendReq(HttpRequest request) {
        try {
            return benzaWebClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    public List<UserCompanyResp> getAlLUsers() {
        logger.info("Запрос на получение всех пользователей компании");
        String existToken = token();
        List<UserCompanyResp> allRecords = new ArrayList<>();
        Integer afterId = null;

        while (true) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            String fullURl = baseBenzaUrl + "/api/v1/users?limit=500&afterId=" + afterId + "&isOrderDesc=true";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(fullURl))
                    .GET()
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + existToken)
                    .build();

            HttpResponse<String> response = sendReq(request);

            if (String.valueOf(response.statusCode()).startsWith("4")) {
                throw new RuntimeException("При запросе всех пользователей возникла ошибка: " + response.body());
            }
            try {
                List<UserCompanyResp> records = objectMapper.readValue(response.body(), AllUsersCompanyResponse.class).listDatas();
                // Если API ничего не вернул — заканчиваем
                if (records == null || records.isEmpty()) {
                    break;
                }

                // Добавляем полученные записи в общий List

                allRecords.addAll(records);

                // Если получили меньше 500 записей,
                // значит это последняя страница
                if (records.size() < 500) {
                    break;
                }
                // Берём ID последней записи
                UserCompanyResp lastUser = records.get(records.size() - 1);
                afterId = lastUser.getId();
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
        }
        allUsersCompany = allRecords;
        return allRecords;
    }

    public void getAllTs() {
        logger.info("Запрос на получение всех транспортов компании");
        String existToken = token();
        List<TsCompanyResp> allRecords = new ArrayList<>();
        Integer afterId = null;

        while (true) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            String fullURl = baseBenzaUrl + "/api/v1/transports?limit=500&afterId=" + afterId + "&isOrderDesc=true";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(fullURl))
                    .GET()
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + existToken)
                    .build();

            HttpResponse<String> response = sendReq(request);

            if (String.valueOf(response.statusCode()).startsWith("4")) {
                throw new RuntimeException("При запросе всех транспортов возникла ошибка: " + response.body());
            }
            try {
                List<TsCompanyResp> records = objectMapper.readValue(response.body(), AllTsCompanyResponse.class).listDatas();

                if (records == null || records.isEmpty()) {
                    break;
                }
                // Добавляем полученные записи в общий List
                allRecords.addAll(records);
                // Если получили меньше 500 записей,
                // значит это последняя страница
                if (records.size() < 500) {
                    break;
                }
                // Берём ID последней записи
                TsCompanyResp lastTS = records.get(records.size() - 1);
                afterId = lastTS.id();

            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
        }

        allTsCompany = allRecords;
    }

    private String token() {
        String curToken = getExistToken();
        if (curToken.isBlank()) {
            logger.info("Получение нового токена");
            AuthRequest authRequest = new AuthRequest(userName, password);
            AuthResponse authResp = newTokenReq(authRequest);
            curToken = authResp.getAccessToken();
            writeNewToken(curToken);
        }

        return curToken;
    }


}
