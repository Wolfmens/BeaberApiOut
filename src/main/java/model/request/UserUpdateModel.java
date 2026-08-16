package model.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UserUpdateModel {
    private String lastname;
    private String firstName;
    private String middleName;
    private String serviceDate;
    private Integer roleId;
    private Boolean isTransportAuthorization;
}
