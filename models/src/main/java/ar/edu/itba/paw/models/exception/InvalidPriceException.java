package ar.edu.itba.paw.models.exception;

public class InvalidPriceException extends RuntimeException {

	public InvalidPriceException(final String message) {
		super(message);
	}
}
