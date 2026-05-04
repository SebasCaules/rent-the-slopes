package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.AtLeastOneImage;
import ar.edu.itba.paw.webapp.validation.annotations.NoOverlappingSpecialPrices;
import ar.edu.itba.paw.webapp.validation.annotations.NoSpecialMatchingDefault;
import ar.edu.itba.paw.webapp.validation.groups.EditGroup;

import java.util.ArrayList;
import java.util.List;

@AtLeastOneImage(groups = EditGroup.class)
@NoOverlappingSpecialPrices(groups = EditGroup.class)
@NoSpecialMatchingDefault(groups = EditGroup.class)
public class EditProductForm extends PublishProductForm {

    private List<Long> existingImageOrder = new ArrayList<>();

    public List<Long> getExistingImageOrder() {
        return existingImageOrder;
    }

    public void setExistingImageOrder(final List<Long> existingImageOrder) {
        this.existingImageOrder = existingImageOrder;
    }
}
