package model.request;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RequestUserCreate {

    private String lastName;
    private String firstName;
    private String middleName;
    private Integer companyId;
    private Integer roleId;
    private Integer authorizationTypeId;
    private Boolean rfidIsMifare;
    private String rfidNumber;
    private String rfidPassword;
    private Boolean isTransportAuthorization;
    private Integer typeLimitId;
    private DailyLimit dailyLimit;
    private MonthlyLimit monthlyLimit;
    private String serviceDate;

}
