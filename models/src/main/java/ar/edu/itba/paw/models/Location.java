

package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.LocationStatus;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "locations")
public class Location {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "country_region", nullable = false)
    private String countryRegion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LocationStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id")
    private User requester;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(unique = true)
    private String slug;

    @Column(nullable = false)
    private boolean featured;

    protected Location() {}

    public Location(final String name, final String countryRegion, final String slug,
                    final LocalDateTime requestedAt) {
        this.name = name;
        this.countryRegion = countryRegion;
        this.slug = slug;
        this.status = LocationStatus.ACTIVE;
        this.requestedAt = requestedAt;
    }

    public Location(final String name, final String countryRegion, final User requester,
                    final LocalDateTime requestedAt) {
        this.name = name;
        this.countryRegion = countryRegion;
        this.requester = requester;
        this.status = LocationStatus.PENDING;
        this.requestedAt = requestedAt;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCountryRegion() { return countryRegion; }
    public LocationStatus getStatus() { return status; }
    public User getRequester() { return requester; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public String getSlug() { return slug; }
    public boolean isFeatured() { return featured; }

    /** Admin approves a pending request: it becomes ACTIVE and receives its catalog slug. */
    public void approve(final String slug) {
        this.status = LocationStatus.ACTIVE;
        this.slug = slug;
    }

    /** Admin rejects a pending request. */
    public void reject() {
        this.status = LocationStatus.REJECTED;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Location)) return false;
        final Location other = (Location) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Location{id=" + id + ", name=" + name + ", status=" + status + "}";
    }
}
