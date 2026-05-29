package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when the email service cannot load a template resource from the
 * classpath. Infrastructure error — not user-facing input.
 * Mapped to HTTP 500 by GlobalExceptionHandler.
 */
public class EmailTemplateLoadException extends RuntimeException {
    public EmailTemplateLoadException(final String templateName, final Throwable cause) {
        super("Cannot load email template: " + templateName, cause);
    }
}
