package ar.edu.itba.paw.models;

import java.util.Objects;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.validation.constraints.NotNull;

@Entity
@Table(name = "images")
public class Image {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @NotNull
    private byte[] bytes;

    @Column(name = "protected", nullable = false)
    private boolean isProtected;

    protected Image() {}

    public Image(final Long id, final byte[] bytes) {
        this(id, bytes, false);
    }

    public Image(final Long id, final byte[] bytes, final boolean isProtected) {
        this.id = id;
        this.bytes = bytes == null ? null : bytes.clone();
        this.isProtected = isProtected;
    }

    public Long getId() { return id; }
    public byte[] getBytes() { return bytes == null ? null : bytes.clone(); }
    public boolean isProtected() { return isProtected; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Image)) return false;
        final Image other = (Image) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Image{id=" + id + ", isProtected=" + isProtected + "}";
    }
}
