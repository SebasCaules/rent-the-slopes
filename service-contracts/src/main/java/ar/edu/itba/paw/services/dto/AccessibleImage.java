package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Image;

public final class AccessibleImage {
    private final Image image;
    private final boolean privateImage;

    public AccessibleImage(final Image image, final boolean privateImage) {
        this.image = image;
        this.privateImage = privateImage;
    }

    public Image getImage() { return image; }
    public boolean isPrivateImage() { return privateImage; }
}
