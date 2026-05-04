package ar.edu.itba.paw.models;

import java.util.Objects;

public class Image {

    private final Long id;
    private final byte[] bytes;
    private final Integer position;
    private final boolean isProtected;

    public Image(final Long id, final byte[] bytes) {
        this(id, bytes, null, false);
    }

    public Image(final Long id, final byte[] bytes, final Integer position) {
        this(id, bytes, position, false);
    }

    public Image(final Long id, final byte[] bytes, final Integer position, final boolean isProtected) {
        this.id = id;
        this.bytes = bytes;
        this.position = position;
        this.isProtected = isProtected;
    }

    public Long getId() { return id; }
    public byte[] getBytes() { return bytes; }
    public Integer getPosition() { return position; }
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
        return "Image{id=" + id + ", position=" + position + ", isProtected=" + isProtected + "}";
    }
}
