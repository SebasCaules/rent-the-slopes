package ar.edu.itba.paw.models;

import java.util.UUID;

public class Image {

    private final UUID id;
    private final byte[] bytes;

    public Image(UUID id, byte[] bytes) {
        this.id = id;
        this.bytes = bytes;
    }

    public UUID getId() { return id; }
    public byte[] getBytes() { return bytes; }
}
