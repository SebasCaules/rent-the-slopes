package ar.edu.itba.paw.models;

import java.util.UUID;

public class Image {

    private final Long id;
    private final byte[] bytes;

    public Image(Long id, byte[] bytes) {
        this.id = id;
        this.bytes = bytes;
    }

    public Long getId() { return id; }
    public byte[] getBytes() { return bytes; }
}
