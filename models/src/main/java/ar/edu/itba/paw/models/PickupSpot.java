package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.time.LocalTime;

/**
 * A pickup spot in a user's catalog: a place (free-text description) with an availability time window.
 * A user can have many. Products offer a subset of their owner's spots (see {@link ProductPickupSpot}).
 * Maps the {@code user_delivery_spots} table.
 */
@Entity
@Table(name = "user_delivery_spots")
public class PickupSpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "description", nullable = false, length = 200)
    private String description;

    @Column(name = "availability_from")
    private LocalTime availabilityFrom;

    @Column(name = "availability_to")
    private LocalTime availabilityTo;

    // Soft delete flag: removing a spot from the catalog flips this to false; reads filter active = true.
    // Primitive boolean: null carries no meaning. Defaults to true so new rows are active.
    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected PickupSpot() {
        // Hibernate
    }

    public PickupSpot(final User user, final String description,
                      final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        this.user = user;
        this.description = description;
        this.availabilityFrom = availabilityFrom;
        this.availabilityTo = availabilityTo;
    }

    public Long getId()                    { return id; }
    public User getUser()                  { return user; }
    public Long getUserId()                { return user != null ? user.getId() : null; }
    public String getDescription()         { return description; }
    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public LocalTime getAvailabilityTo()   { return availabilityTo; }
    public boolean isActive()              { return active; }

    // Domain mutations invoked by the persistence/service layer (over a managed entity).
    public void deactivate() { this.active = false; }

    public void updateDetails(final String description,
                              final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        this.description = description;
        this.availabilityFrom = availabilityFrom;
        this.availabilityTo = availabilityTo;
    }
}
