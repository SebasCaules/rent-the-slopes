package ar.edu.itba.paw.webapp.validation;

import java.time.LocalDate;

/**
 * Contract consumed by {@code @NonOverlappingPause} so the constraint is decoupled from any specific
 * form. The {@code productId} is server-supplied context (set by the controller from the path, never
 * bound from user input).
 */
public interface PauseOverlapTarget {
    Long getProductId();
    LocalDate getPauseFrom();
    LocalDate getPauseTo();
}
