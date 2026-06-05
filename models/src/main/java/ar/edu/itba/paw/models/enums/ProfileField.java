package ar.edu.itba.paw.models.enums;

/**
 * The three legacy profile fields that seeded the pickup-spot catalog in migration V48
 * ({@code address}, {@code availability_from}, {@code availability_to}). Used by the onboarding
 * wall to tell a "partial profile" user which fields they still need so they can create their
 * first pickup spot. Implements {@link HasMessageCode} for i18n in the view (no hardcoded text).
 */
public enum ProfileField implements HasMessageCode {
    ADDRESS("profile.field.address"),
    AVAILABILITY_FROM("profile.field.availabilityFrom"),
    AVAILABILITY_TO("profile.field.availabilityTo");

    private final String messageCode;

    ProfileField(final String messageCode) {
        this.messageCode = messageCode;
    }

    @Override
    public String getMessageCode() {
        return messageCode;
    }
}
