package ar.edu.itba.paw.webapp.form;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface HasProductImages {
    List<MultipartFile> getProductImages();
}
