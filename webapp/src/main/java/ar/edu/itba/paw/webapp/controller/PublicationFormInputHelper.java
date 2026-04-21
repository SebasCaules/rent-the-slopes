package ar.edu.itba.paw.webapp.controller;

import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class PublicationFormInputHelper {

    public String normalizeRequiredText(final String value) {
        return value.trim();
    }

    public String normalizeOptionalText(final String value) {
        return value == null ? "" : value.trim();
    }

    public List<byte[]> extractImages(final List<MultipartFile> files, final BindingResult errors) {
        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : files.stream().filter(f -> f != null && !f.isEmpty()).toList()) {
            try {
                result.add(file.getBytes());
            } catch (final IOException ex) {
                errors.rejectValue("productImages", "validation.publishProductForm.productImages.processing",
                        "Ocurrio un error al procesar las imagenes, intenta de nuevo.");
                return List.of();
            }
        }
        return result;
    }
}

