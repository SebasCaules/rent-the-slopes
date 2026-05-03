package ar.edu.itba.paw.webapp.binding;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

public class CommaDecimalEditorTest {

    private CommaDecimalEditor editor;

    @BeforeEach
    public void setUp() {
        // 1. Arrange (shared)
        editor = new CommaDecimalEditor();
    }

    @Test
    public void testSetAsTextWhenCommaInputParsesAsBigDecimal() {
        // 1. Arrange
        final String input = "1,57";

        // 2. Exercise
        editor.setAsText(input);
        final Object result = editor.getValue();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(0, new BigDecimal("1.57").compareTo((BigDecimal) result));
    }

    @Test
    public void testSetAsTextWhenIntegerInputParsesAsBigDecimal() {
        // 1. Arrange
        final String input = "45";

        // 2. Exercise
        editor.setAsText(input);
        final Object result = editor.getValue();

        // 3. Assert
        Assertions.assertEquals(0, new BigDecimal("45").compareTo((BigDecimal) result));
    }

    @Test
    public void testSetAsTextWhenDotInputThrowsIllegalArgument() {
        // 1. Arrange
        final String input = "1.57";

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(IllegalArgumentException.class, () -> editor.setAsText(input));
    }

    @Test
    public void testSetAsTextWhenInputIsBlankSetsValueToNull() {
        // 1. Arrange
        final String input = "   ";

        // 2. Exercise
        editor.setAsText(input);

        // 3. Assert
        Assertions.assertNull(editor.getValue());
    }

    @Test
    public void testSetAsTextWhenInputIsNullSetsValueToNull() {
        // 1. Arrange — null input

        // 2. Exercise
        editor.setAsText(null);

        // 3. Assert
        Assertions.assertNull(editor.getValue());
    }

    @Test
    public void testSetAsTextWhenInputIsNotANumberThrowsIllegalArgument() {
        // 1. Arrange
        final String input = "abc";

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(IllegalArgumentException.class, () -> editor.setAsText(input));
    }

    @Test
    public void testGetAsTextWhenValueHasDotReturnsCommaSeparator() {
        // 1. Arrange
        editor.setValue(new BigDecimal("1.57"));

        // 2. Exercise
        final String text = editor.getAsText();

        // 3. Assert
        Assertions.assertEquals("1,57", text);
    }

    @Test
    public void testGetAsTextWhenValueIsNullReturnsEmptyString() {
        // 1. Arrange
        editor.setValue(null);

        // 2. Exercise
        final String text = editor.getAsText();

        // 3. Assert
        Assertions.assertEquals("", text);
    }
}
