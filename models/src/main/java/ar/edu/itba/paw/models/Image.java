package ar.edu.itba.paw.models;

public class Image {

    private final Long id;
    private final byte[] bytes;
    private final Integer position;
    private final boolean isProtected;

    public Image(Long id, byte[] bytes) {
        this(id, bytes, null, false);
    }

    public Image(Long id, byte[] bytes, Integer position) {
        this(id, bytes, position, false);
    }

    public Image(Long id, byte[] bytes, Integer position, boolean isProtected) {
        this.id = id;
        this.bytes = bytes;
        this.position = position;
        this.isProtected = isProtected;
    }

    public Long getId() { return id; }
    public byte[] getBytes() { return bytes; }
    public Integer getPosition() { return position; }
    public boolean isProtected() { return isProtected; }
}
