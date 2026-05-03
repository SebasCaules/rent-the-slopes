package ar.edu.itba.paw.webapp.binding;

import java.beans.PropertyEditorSupport;
import java.math.BigDecimal;

public class CommaDecimalEditor extends PropertyEditorSupport {

    @Override
    public void setAsText(final String text) {
        if (text == null) {
            setValue(null);
            return;
        }
        final String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            setValue(null);
            return;
        }
        if (trimmed.indexOf('.') >= 0) {
            throw new IllegalArgumentException(
                    "El precio debe usar coma como separador decimal (ej: 1,57). Los puntos no estan permitidos.");
        }
        final String normalized = trimmed.replace(',', '.');
        try {
            setValue(new BigDecimal(normalized));
        } catch (final NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "El precio debe usar coma como separador decimal (ej: 1,57). Los puntos no estan permitidos.", ex);
        }
    }

    @Override
    public String getAsText() {
        final Object value = getValue();
        if (value == null) {
            return "";
        }
        return value.toString().replace('.', ',');
    }
}
