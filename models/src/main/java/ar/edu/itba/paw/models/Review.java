package ar.edu.itba.paw.models;

import org.hibernate.annotations.ListIndexBase;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
import javax.persistence.ManyToOne;
import javax.persistence.OrderColumn;
import javax.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;


@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_id", nullable = false, unique = true)
    private Rent rent;

    @Column(name = "rating", nullable = false)
    private short rating;

    @Column(name = "comment")
    private String comment;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "reply")
    private String reply;

    @Column(name = "reply_created_at")
    private LocalDateTime replyCreatedAt;

    // Public review photos uploaded by the renter. Write-once at creation (no reorder/delete UI),
    // so the @OrderColumn churn that pushed product_images to native SQL never happens here, and
    // mapping it only on this entity keeps a single owner of review_images. LAZY: paginated reads
    // use the 1+1 model (see ReviewJpaDao) to avoid N+1.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "review_images",
            joinColumns = @JoinColumn(name = "review_id"),
            inverseJoinColumns = @JoinColumn(name = "image_id")
    )
    @OrderColumn(name = "position")
    @ListIndexBase(1)
    private List<Image> images = new ArrayList<>();

    /* package */ Review() {
        // Para Hibernate
    }

    public Review(final Rent rent, final int rating, final String comment, final LocalDateTime createdAt) {
        this.rent = rent;
        this.rating = (short) rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Rent getRent() {
        return rent;
    }

    public Long getRentId() {
        return rent.getId();
    }

    public Long getProductId() {
        return rent.getProduct().getId();
    }

    public User getReviewer() {
        return rent.getRenter();
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getReply() { return reply; }
    public LocalDateTime getReplyCreatedAt() { return replyCreatedAt; }
    public boolean hasReply() { return reply != null; }

    public List<Image> getImages() {
        return images == null ? Collections.emptyList() : Collections.unmodifiableList(images);
    }

    /** Mutación de dominio: las fotos se agregan una sola vez, al crear la review. */
    public void addImages(final List<Image> imgs) {
        this.images.addAll(imgs);
    }

    public void addReply(final String reply, final LocalDateTime repliedAt) {
        this.reply = reply;
        this.replyCreatedAt = repliedAt;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Review)) return false;
        final Review other = (Review) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Review{id=" + id + ", rentId=" + rent.getId() + ", rating=" + rating + "}";
    }
}
