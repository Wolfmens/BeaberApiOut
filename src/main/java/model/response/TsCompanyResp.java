package model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TsCompanyResp(
        Integer id,
        String name,
        String rfidNumber
) {
}
