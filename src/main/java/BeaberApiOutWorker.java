import client.AppProperties;
import client.BenzaClient;
import client.ServioClient;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import model.request.*;
import model.response.SerivoBalanceResponse;
import model.response.SerivoCardsResponse;
import model.response.UserCompanyResp;
import model.response.UserTsResponse;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class BeaberApiOutWorker {

    private static final Logger logger = Logger.getLogger(BeaberApiOutWorker.class.getName());
    private final BenzaClient benzaClient = new BenzaClient();
    private final ServioClient servioClient = new ServioClient();

    private List<UserCompanyResp> allUsersCompany;

    public void execute() {
        logger.info("Start out servio worker");
        SerivoCardsResponse serivoCardsResponse = servioClient.cardsMethod();
        SerivoBalanceResponse serivoBalanceResponse = servioClient.balancesLimitsOfflineMethod();
        Map<Boolean, Map<PairKeyCardOwnerId, List<List<String>>>> isUser2ParamsToPairCardAndOwnerIdByCadsMethodUsersProcess = Optional
                .ofNullable(serivoCardsResponse.data())
                .map(SerivoCardsResponse.Data::rows)
                .orElseThrow(() -> new RuntimeException("Data cards from for Benza null"))
                .stream()
                .collect(Collectors.groupingBy(it -> StringUtils.isBlank(it.get(3)) || // пусто или 102 == водитель, 101 == ТС
                        "102".equalsIgnoreCase(it.get(3))))
                .entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        it -> it.getValue().stream().
                                collect(Collectors.groupingBy((List<String> paramIt) -> new PairKeyCardOwnerId(paramIt.get(1), paramIt.get(2))))));


        allUsersCompany = benzaClient.getAlLUsers();
        benzaClient.getAllTs();

        usersProcess(isUser2ParamsToPairCardAndOwnerIdByCadsMethodUsersProcess.get(true), serivoBalanceResponse);
        transportProcess(isUser2ParamsToPairCardAndOwnerIdByCadsMethodUsersProcess.get(false), serivoBalanceResponse);

        logger.info("Finish out servio worker");
    }

    private void usersProcess(Map<PairKeyCardOwnerId, List<List<String>>> paramsOwnerIdByCadsMethod, SerivoBalanceResponse serivoBalanceResponse) {
        logger.info("Start user creating process");
        if (MapUtils.isNotEmpty(paramsOwnerIdByCadsMethod)) {
            RequestUpdateUserBenzaModel request = forUsersFrom(paramsOwnerIdByCadsMethod, serivoBalanceResponse);

            List<String> createdUsersRfidNumbers = sendBenzaNewUsers(request);

            List<String> usersNumbersForBlock = request.getItems()
                    .stream()
                    .filter(pairIt -> pairIt.getKey().equals(true))
                    .map(Pair::getValue)
                    .map(RequestUserCreate::getRfidNumber)
                    .filter(createdUsersRfidNumbers::contains)
                    .toList();

            List<Integer> allUsersIdsCompanyFroBlocking = sendBenzaGetAllUsersCompany(usersNumbersForBlock);

            sendBenzaBlockStatusNewUsers(allUsersIdsCompanyFroBlocking);
        } else {
            logger.info("Cards is users is empty");
        }
    }

    private void transportProcess(Map<PairKeyCardOwnerId, List<List<String>>> paramsOwnerIdByCadsMethod, SerivoBalanceResponse serivoBalanceResponse) {
        logger.info("Start process for transport creating");
        if (MapUtils.isNotEmpty(paramsOwnerIdByCadsMethod)) {
            RequestTSUpdateBenzaModel request = forTSFrom(paramsOwnerIdByCadsMethod, serivoBalanceResponse);
            sendBenzaNewTransports(request);
        } else {
            logger.info("Cards is transports is empty");
        }

    }

    private void sendBenzaNewTransports(RequestTSUpdateBenzaModel request) {
        logger.info("Подготовка запроса в Бензу");
        List<RequestTSCreate> reqList = request.items();
        logger.info("Отправляем запросы сохранения ТС-ов");
        int butchSize = 5;
        List<String> usersRfidNumber = new ArrayList<>(reqList.size());
        for (int i = 0; i < reqList.size(); i += butchSize) {
            int end = Math.min(i + butchSize, reqList.size());
            List<RequestTSCreate> listReqBatch = reqList.subList(i, end);
            List<String> namesNewTS = listReqBatch.stream()
                    .filter(Objects::nonNull)
                    .map(RequestTSCreate::getName).toList();
            logger.info("Отправляем пакет новых транспортов: " + namesNewTS);
            listReqBatch.forEach(requestTSCreate -> {
                UserTsResponse createdUser = benzaClient.sendBenzaCreateNewTS(requestTSCreate);
                if (Boolean.FALSE.equals(createdUser.getIsSuccess())) {
                    logger.info(String.format("Пользователь по имени: %s и rfidNumber: %s не создан!!",
                            requestTSCreate.getName(),
                            requestTSCreate.getRfidNumber()));
                } else {
                    logger.info("Транспорт создан: " + createdUser);
                    String rfidNumber = StringUtils.isNoneBlank(requestTSCreate.getRfidNumber()) ? requestTSCreate.getRfidNumber() : StringUtils.EMPTY;
                    usersRfidNumber.add(rfidNumber);
                }
            });
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException("Ошибка при сохранении пользователей " + e);
            }
        }
        logger.info("Создание пользователей прошло успешно. Создано: " + usersRfidNumber.size() + " пользователей");

    }

    private RequestTSUpdateBenzaModel forTSFrom(Map<PairKeyCardOwnerId, List<List<String>>> paramsOwnerIdByCadsMethod, SerivoBalanceResponse serivoBalanceResponse) {

        Map<PairKeyCardOwnerId, List<List<String>>> paramsToPairCardAndOwnerIdByBalanceMethod = Optional.ofNullable(serivoBalanceResponse.data())
                .map(SerivoCardsResponse.Data::rows)
                .orElseThrow(() -> new RuntimeException("Data Balance from for Benza null"))
                .stream()
                .collect(Collectors.groupingBy(it -> new PairKeyCardOwnerId(it.get(2), it.getFirst())));

        List<RequestTSCreate> items = new ArrayList<>();

        paramsOwnerIdByCadsMethod.forEach((k, v) -> {
                    List<List<String>> values = paramsToPairCardAndOwnerIdByBalanceMethod.get(k);
                    if (CollectionUtils.isEmpty(values)) {
                        throw new RuntimeException(String.format("Balances data is null by key=%s", k));
                    }
                    List<String> cardsVal = v.getFirst();
                    List<String> balancesVal = values.getFirst();

                    items.add(getTransportReq(cardsVal, balancesVal));

                }
        );

        return new RequestTSUpdateBenzaModel(items);
    }

    private RequestTSCreate getTransportReq(List<String> cardsVal, List<String> balancesVal) {
        RequestTSCreate item = new RequestTSCreate();

        String cardholder = cardsVal.get(14);
        if (cardholder == null) {
            cardholder = StringUtils.EMPTY;
        }
        item.setName(cardholder);

        String cardId = cardsVal.get(1);
        if (cardId == null) {
            cardId = StringUtils.EMPTY;
        }
        item.setNumber(cardId);

        String vcard = cardsVal.get(13);
        if (!StringUtils.isNumeric(vcard)) {
            vcard = StringUtils.EMPTY;
        } else {
            vcard = new BigInteger(vcard, 10)
                    .toString(16)
                    .toUpperCase();
        }
        item.setRfidNumber(vcard);

        String ownerId = cardsVal.get(2);
        item.setModel(ownerId);

        item.setCompanyId(AppProperties.company_id);
        item.setRfidIsMifare(true);
        item.setTypeLimitId(5);

        DailyLimit dailyLimit = new DailyLimit(BigDecimal.ZERO, BigDecimal.ZERO);
        String reqDayLimit = balancesVal.get(11);
        if (StringUtils.isNotBlank(reqDayLimit) && StringUtils.isNumeric(reqDayLimit)) {
            dailyLimit = new DailyLimit(new BigDecimal(reqDayLimit), BigDecimal.ZERO);

        }
        item.setDailyLimit(dailyLimit);

        MonthlyLimit monthlyLimit = new MonthlyLimit(BigDecimal.ZERO, BigDecimal.ZERO);
        String reqMonthlyLimit = balancesVal.get(14);
        if (StringUtils.isNotBlank(reqMonthlyLimit) && StringUtils.isNumeric(reqMonthlyLimit)) {
            monthlyLimit = new MonthlyLimit(new BigDecimal(reqMonthlyLimit), BigDecimal.ZERO);
        }
        item.setMonthlyLimit(monthlyLimit);

        String finalDate = cardsVal.get(5);
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        if (finalDate == null) {
            finalDate = StringUtils.EMPTY;
        } else {
            try {
                finalDate = LocalDateTime.parse(finalDate, dateTimeFormatter).toString();
            } catch (DateTimeParseException exception) {
                finalDate = StringUtils.EMPTY;
            }
        }
        item.setServiceDate(finalDate);

        return item;
    }

    private RequestUpdateUserBenzaModel forUsersFrom(Map<PairKeyCardOwnerId, List<List<String>>> paramsOwnerIdByCadsMethod, SerivoBalanceResponse serivoBalanceResponse) {
        Map<PairKeyCardOwnerId, List<List<String>>> paramsToPairCardAndOwnerIdByBalanceMethod = Optional.ofNullable(serivoBalanceResponse.data())
                .map(SerivoCardsResponse.Data::rows)
                .orElseThrow(() -> new RuntimeException("Data Balance from for Benza null"))
                .stream()
                .collect(Collectors.groupingBy(it -> new PairKeyCardOwnerId(it.get(2), it.getFirst())));

        List<Pair<Boolean, RequestUserCreate>> items = new ArrayList<>();

        paramsOwnerIdByCadsMethod.forEach((k, v) -> {
            List<List<String>> values = paramsToPairCardAndOwnerIdByBalanceMethod.get(k);
            if (CollectionUtils.isEmpty(values)) {
                throw new RuntimeException(String.format("Balances data is null by key=%s", k));
            }
            List<String> cardsVal = v.getFirst();
            List<String> balancesVal = values.getFirst();

            items.add(getPairUser(cardsVal, balancesVal));

        });

        return new RequestUpdateUserBenzaModel(items);
    }

    private Pair<Boolean, RequestUserCreate> getPairUser(List<String> cardsVal, List<String> balancesVal) {
        String isEnabled = cardsVal.get(3);
        RequestUserCreate item = new RequestUserCreate();

        String cardId = cardsVal.get(1);
        if (cardId == null) {
            cardId = StringUtils.EMPTY;
        }
        item.setFirstName(cardId);

        String ownerId = cardsVal.get(2);
        item.setMiddleName(ownerId);

        String cardholder = cardsVal.get(14);
        if (cardholder == null) {
            cardholder = StringUtils.EMPTY;
        }
        item.setLastName(cardholder);

        String vcard = cardsVal.get(13);
        if (!StringUtils.isNumeric(vcard)) {
            vcard = StringUtils.EMPTY;
        } else {
            vcard = new BigInteger(vcard, 10)
                    .toString(16)
                    .toUpperCase();
        }
        item.setRfidNumber(vcard);

        String finalDate = cardsVal.get(5);
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
        if (finalDate == null) {
            finalDate = StringUtils.EMPTY;
        } else {
            try {
                finalDate = LocalDateTime.parse(finalDate, dateTimeFormatter).toString();
            } catch (DateTimeParseException exception) {
                finalDate = StringUtils.EMPTY;
            }
        }
        item.setServiceDate(finalDate);

        item.setIsTransportAuthorization(true);
        item.setCompanyId(AppProperties.company_id);
        item.setRoleId(5);
        item.setAuthorizationTypeId(0);
        item.setRfidIsMifare(true);
        item.setRfidPassword(null);
        item.setTypeLimitId(5);

        DailyLimit dailyLimit = new DailyLimit(BigDecimal.ZERO, BigDecimal.ZERO);
        String reqDayLimit = balancesVal.get(11);
        if (StringUtils.isNotBlank(reqDayLimit) && StringUtils.isNumeric(reqDayLimit)) {
            dailyLimit = new DailyLimit(new BigDecimal(reqDayLimit), BigDecimal.ZERO);

        }
        item.setDailyLimit(dailyLimit);

        MonthlyLimit monthlyLimit = new MonthlyLimit(BigDecimal.ZERO, BigDecimal.ZERO);
        String reqMonthlyLimit = balancesVal.get(14);
        if (StringUtils.isNotBlank(reqMonthlyLimit) && StringUtils.isNumeric(reqMonthlyLimit)) {
            monthlyLimit = new MonthlyLimit(new BigDecimal(reqMonthlyLimit), BigDecimal.ZERO);
        }
        item.setMonthlyLimit(monthlyLimit);

        return Pair.of(Boolean.valueOf(isEnabled), item);
    }

    private List<String> sendBenzaNewUsers(RequestUpdateUserBenzaModel request) {
        logger.info("Подготовка запроса в Бензу");
        List<RequestUserCreate> reqList = request.getItems()
                .stream()
                .map(Pair::getValue)
                .toList();
        logger.info("Отправляем запросы сохранения юзеров");
        int butchSize = 5;
        List<String> usersRfidNumber = new ArrayList<>(reqList.size());
        for (int i = 0; i < reqList.size(); i += butchSize) {
            int end = Math.min(i + butchSize, reqList.size());
            List<RequestUserCreate> listReqBatch = reqList.subList(i, end);
            List<String> namesNewUsers = listReqBatch.stream()
                    .filter(Objects::nonNull)
                    .map(RequestUserCreate::getFirstName).toList();
            logger.info("Отправляем пакет новых пользователей: " + namesNewUsers);
            listReqBatch.forEach(requestUserCreate -> {
                UserTsResponse createdUser = benzaClient.sendBenzaCreateNewUsers(requestUserCreate);
                if (Boolean.FALSE.equals(createdUser.getIsSuccess())) {
                    logger.info(String.format("Пользователь по имени: %s и rfidNumber: %s не создан!!",
                            requestUserCreate.getFirstName(),
                            requestUserCreate.getRfidNumber()));
                } else {
                    logger.info("Пользователь создан: " + createdUser);
                    String rfidNumber = StringUtils.isNoneBlank(requestUserCreate.getRfidNumber()) ? requestUserCreate.getRfidNumber() : StringUtils.EMPTY;
                    usersRfidNumber.add(rfidNumber);
                }
            });
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException("Ошибка при сохранении пользователей " + e);
            }
        }
        logger.info("Создание пользователей прошло успешно. Создано: " + usersRfidNumber.size() + " пользователей");

        return usersRfidNumber;
    }

    private List<Integer> sendBenzaGetAllUsersCompany(List<String> usersNumbersForBlock) {
        logger.info("Подготовка запроса в Бензу");
        List<Integer> resp = allUsersCompany.stream()
                .filter(it -> usersNumbersForBlock.contains(it.getRfidNumber()))
                .map(UserCompanyResp::getId)
                .toList();
        logger.info("Получено пользователей для блокировки: " + resp.size());

        return resp;
    }

    private void sendBenzaBlockStatusNewUsers(List<Integer> blockIds) {
        logger.info("Подготовка к запросу в Бенза для блокировки пользователей");
        logger.info("Отправляем запросы блокировки юзеров");
        int butchSize = 5;
        for (int i = 0; i < blockIds.size(); i += butchSize) {
            int end = Math.min(i + butchSize, blockIds.size());
            List<Integer> idsButchList = blockIds.subList(i, end);
            logger.info("Обновляем пользователей по ids: " + idsButchList);
            idsButchList.forEach(id -> {
                UserTsResponse createdUser = benzaClient.sendBenzaUpdateUserStatus(id);
                if (Boolean.FALSE.equals(createdUser.getIsSuccess())) {
                    logger.info(String.format("Пользователь по id: %s, не блокирован!!", id));
                } else {
                    logger.info("Пользователь заблокирован id: " + id);
                }
            });
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException("Ошибка при обновлении пользователей " + e);
            }
        }
        logger.info("Блокировка пользователей прошло успешно");
    }

    @Getter
    @Setter
    @AllArgsConstructor
    @ToString
    private static class PairKeyCardOwnerId {
        private String cardId;
        private String ownerId;

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            PairKeyCardOwnerId that = (PairKeyCardOwnerId) o;
            return Objects.equals(cardId, that.cardId) && Objects.equals(ownerId, that.ownerId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(cardId, ownerId);
        }
    }
}
