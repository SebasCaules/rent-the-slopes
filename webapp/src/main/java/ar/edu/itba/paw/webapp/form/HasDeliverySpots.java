package ar.edu.itba.paw.webapp.form;

import java.util.List;

/**
 * Contract for forms carrying a list of free-text delivery spots, so the
 * {@code @UniqueDeliverySpots} validator stays decoupled from any specific form.
 */
public interface HasDeliverySpots {
    List<String> getDeliverySpots();
}
