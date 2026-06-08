package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Size;

public interface HasCategoryAndSize {
    Category getCategory();
    Size getSize();
}
