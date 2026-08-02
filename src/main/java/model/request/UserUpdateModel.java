package model.request;

public record UserUpdateModel(
        String lastname,
        String firstName,
        String middleName,
        String serviceDate,
        Integer roleId,
        Boolean isTransportAuthorization,
        Integer authorizationTypeId) {
}
