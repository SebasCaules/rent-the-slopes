package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.ValidProfilePicture;
import org.springframework.web.multipart.MultipartFile;

public class UpdateProfilePictureForm {

    @ValidProfilePicture
    private MultipartFile picture;

    public MultipartFile getPicture() { return picture; }
    public void setPicture(MultipartFile picture) { this.picture = picture; }
}
