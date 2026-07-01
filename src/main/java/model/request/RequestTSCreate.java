package model.request;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.Objects;

@Getter
@Setter
@ToString
public class RequestTSCreate {

    private String name;
    private String number;
    private String model;
    private Integer companyId;
    private Boolean rfidIsMifare;
    private String rfidNumber;
    private Integer typeLimitId;
    private DailyLimit dailyLimit;
    private MonthlyLimit monthlyLimit;
    private String serviceDate;

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        RequestTSCreate that = (RequestTSCreate) o;
        return Objects.equals(name, that.name) && Objects.equals(number, that.number) && Objects.equals(model, that.model) && Objects.equals(companyId, that.companyId) && Objects.equals(rfidIsMifare, that.rfidIsMifare) && Objects.equals(rfidNumber, that.rfidNumber) && Objects.equals(typeLimitId, that.typeLimitId) && Objects.equals(dailyLimit, that.dailyLimit) && Objects.equals(monthlyLimit, that.monthlyLimit) && Objects.equals(serviceDate, that.serviceDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, number, model, companyId, rfidIsMifare, rfidNumber, typeLimitId, dailyLimit, monthlyLimit, serviceDate);
    }
}
