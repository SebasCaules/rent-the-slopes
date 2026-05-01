package ar.edu.itba.paw.webapp.form;

import java.util.ArrayList;
import java.util.List;

public class EditProductForm extends PublishProductForm {

    private List<Long> existingImageOrder = new ArrayList<>();

    public List<Long> getExistingImageOrder() {
        return existingImageOrder;
    }

    public void setExistingImageOrder(final List<Long> existingImageOrder) {
        this.existingImageOrder = existingImageOrder;
    }
}
