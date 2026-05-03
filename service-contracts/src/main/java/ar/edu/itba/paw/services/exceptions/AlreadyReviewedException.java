package ar.edu.itba.paw.services.exceptions;

public class AlreadyReviewedException extends RuntimeException {
    public AlreadyReviewedException() {
        super("A review already exists for this rent");
    }
}
