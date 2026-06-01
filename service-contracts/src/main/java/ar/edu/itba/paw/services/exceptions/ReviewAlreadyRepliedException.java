package ar.edu.itba.paw.services.exceptions;

public class ReviewAlreadyRepliedException extends RuntimeException {

    public ReviewAlreadyRepliedException() {
        super("Review already has a provider reply");
    }
}
