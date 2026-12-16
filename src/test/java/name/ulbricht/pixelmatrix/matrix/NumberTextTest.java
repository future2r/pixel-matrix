package name.ulbricht.pixelmatrix.matrix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.OptionalDouble;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class NumberTextTest {

    private static final NumberText ENGLISH = new NumberText(Locale.US);
    private static final NumberText GERMAN = new NumberText(Locale.GERMANY);

    @ParameterizedTest
    @CsvSource({"1, 1", "-2, -2", "+3, 3", "0.5, 0.5", ".25, 0.25", "4., 4", "1/4, 0.25", "'-1 / 8', -0.125",
                "1.5/3, 0.5", "−2, -2", "' 7 ', 7"})
    void reading(final String text, final double value) {
        assertEquals(OptionalDouble.of(value), ENGLISH.parse(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-", ".", "0,5", "1,000.5", "1/0", "1/", "/2", "1/2/3", "1e3", "x", "NaN", "--1"})
    void invalidTexts(final String text) {
        assertEquals(OptionalDouble.empty(), ENGLISH.parse(text));
    }

    @Test
    void theLocaleDecidesAboutTheSeparator() {
        assertEquals(OptionalDouble.of(0.5), GERMAN.parse("0,5"));
        assertEquals(OptionalDouble.empty(), GERMAN.parse("0.5"));
        assertEquals("0,5", GERMAN.format(0.5));
    }

    @Test
    void writing() {
        assertEquals("0", ENGLISH.format(-0.0));
        assertEquals("16", ENGLISH.format(16));
        assertEquals("1000000", ENGLISH.format(1_000_000));
        assertEquals("0.393", ENGLISH.format(0.393));
        assertEquals("1/9", ENGLISH.format(1 / 9.0));
        assertEquals("-2/3", ENGLISH.format(-2 / 3.0));
        assertEquals("3.14159265", ENGLISH.format(3.14159265));
    }

    @Test
    void whatIsWrittenCanBeRead() {
        for (final var value : new double[] {0.1 + 0.2, Math.PI, 1e-12, 1e20, 7 / 273.0, -1 / 3.0}) {
            assertEquals(OptionalDouble.of(value), GERMAN.parse(GERMAN.format(value)));
        }
    }

    @Test
    void rounding() {
        assertEquals("1,24", GERMAN.formatRounded(1.235001, 2));
        assertEquals("2", GERMAN.formatRounded(1.999, 2));
        assertEquals("0", GERMAN.formatRounded(-0.001, 2));
        assertEquals("∞", GERMAN.formatRounded(Double.POSITIVE_INFINITY, 2));
        assertEquals("-∞", GERMAN.formatRounded(Double.NEGATIVE_INFINITY, 2));
        assertEquals("?", GERMAN.formatRounded(Double.NaN, 2));
    }
}
