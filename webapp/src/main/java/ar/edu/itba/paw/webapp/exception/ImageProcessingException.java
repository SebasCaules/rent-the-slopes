package ar.edu.itba.paw.webapp.exception;

public class ImageProcessingException extends RuntimeException {

    public ImageProcessingException(final String message, final Throwable cause) {
        super(message, cause);
    }

    public ImageProcessingException(final Throwable cause) {
        super(cause);
    }

}
