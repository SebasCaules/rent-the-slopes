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
import javax.persistence.Transient;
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

    // WRITE-ONLY: addImages() mutates this collection so Hibernate inserts review_images join rows
    // on flush. Never read it — every Image entity carries its full BLOB. Reads use imageIds below.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "review_images",
            joinColumns = @JoinColumn(name = "review_id"),
            inverseJoinColumns = @JoinColumn(name = "image_id")
    )
    @OrderColumn(name = "position")
    @ListIndexBase(1)
    private List<Image> images = new ArrayList<>();

    // Image ids only, in display order. @Transient: hydrated by ReviewJpaDao via a native projection
    // of review_images that never touches the images table (and never materialises the BLOBs).
    // Mirrors Product.imageIds. The actual bytes are served one-at-a-time by ImageController.
    @Transient
    private List<Long> imageIds = new ArrayList<>();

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

    public List<Long> getImageIds() {
        return imageIds == null ? Collections.emptyList() : Collections.unmodifiableList(imageIds);
    }

    // Hydrated by ReviewJpaDao (native review_images projection) — never triggers a DB write.
    public void setImageIds(final List<Long> imageIds) {
        this.imageIds = imageIds;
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
