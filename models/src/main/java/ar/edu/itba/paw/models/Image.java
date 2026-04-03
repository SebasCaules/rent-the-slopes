package ar.edu.itba.paw.models;

public class Image {

    private final Long id;
    private final byte[] bytes;
    private final Integer position;

    // sin posición, para fotos de perfil
    public Image(Long id, byte[] bytes) {
        this(id, bytes, null);
    }

    // con posición, para fotos de productos
    public Image(Long id, byte[] bytes, Integer position) {
        this.id = id;
        this.bytes = bytes;
        this.position = position;
    }

    public Long getId() { return id; }
    public byte[] getBytes() { return bytes; }
    public Integer getPosition() { return position; }
}
