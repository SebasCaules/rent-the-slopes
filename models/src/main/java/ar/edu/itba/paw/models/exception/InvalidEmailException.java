package ar.edu.itba.paw.models.exception;

public class InvalidEmailException extends RuntimeException {

	public InvalidEmailException(final String message) {
		super(message);
	}
}
