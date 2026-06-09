package ar.edu.itba.paw.webapp.exception;

public class ImageProcessingException extends RuntimeException {

    // H-38: cause-only — the user-facing message comes from the i18n error/500 view (mapped in
    // GlobalExceptionHandler), not a hardcoded Spanish string passed in here.
    public ImageProcessingException(final Throwable cause) {
        super(cause);
    }

}
