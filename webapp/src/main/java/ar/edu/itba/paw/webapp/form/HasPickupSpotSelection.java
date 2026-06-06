package ar.edu.itba.paw.webapp.form;

import java.util.List;

/**
 * Contract for a publish/edit form that offers pickup spots: ids selected from the user's catalog
 * plus brand-new spots added inline. Lets {@code @AtLeastOnePickupSpot} stay decoupled from the
 * concrete form (so it can validate both {@code PublishProductForm} and {@code EditProductForm}).
 */
public interface HasPickupSpotSelection {
    List<Long> getSelectedSpotIds();
    List<NewPickupSpotFormEntry> getNewSpots();
}
