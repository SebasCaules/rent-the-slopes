package ar.edu.itba.paw.models.enums;

import javax.persistence.AttributeConverter;
import javax.persistence.Converter;

@Converter(autoApply = false)
public class UserRoleAttributeConverter implements AttributeConverter<UserRole, String> {

    @Override
    public String convertToDatabaseColumn(final UserRole role) {
        return role == null ? null : role.getAuthority();
    }

    @Override
    public UserRole convertToEntityAttribute(final String dbValue) {
        return dbValue == null ? null : UserRole.fromAuthority(dbValue);
    }
}
