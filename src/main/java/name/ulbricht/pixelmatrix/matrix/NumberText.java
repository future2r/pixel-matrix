package name.ulbricht.pixelmatrix.matrix;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.regex.Pattern;

/// Reads and writes numbers with the decimal separator of a locale.
///
/// Fractions such as `1/9` are allowed. Reading is strict: there are no grouping separators, and the decimal
/// separator of another locale is an error, so that 0.5 does not become 5.
public final class NumberText {

    /// Numbers with more digits after the separator are written as a fraction, if there is an exact one.
    private static final int MAX_DECIMALS = 6;
    private static final int MAX_DENOMINATOR = 1000;

    private final char separator;
    private final Pattern pattern;

    /// Creates a format.
    ///
    /// @param locale determines the decimal separator
    public NumberText(final Locale locale) {
        this.separator = DecimalFormatSymbols.getInstance(locale).getDecimalSeparator();
        final var quoted = Pattern.quote(String.valueOf(this.separator));
        final var number = "[+-]?(?:[0-9]+(?:" + quoted + "[0-9]*)?|" + quoted + "[0-9]+)";
        this.pattern = Pattern.compile("(" + number + ")(?:\\s*/\\s*(" + number + "))?");
    }

    /// {@return the number, or empty if the text is not a number}
    ///
    /// @param text the text, with or without spaces around it
    public OptionalDouble parse(final String text) {
        // some keyboards and other programs deliver the typographic minus sign
        final var matcher = this.pattern.matcher(text.strip().replace('−', '-'));
        if (!matcher.matches()) {
            return OptionalDouble.empty();
        }
        final var value = toDouble(matcher.group(1)) / (matcher.group(2) == null ? 1 : toDouble(matcher.group(2)));
        return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    private double toDouble(final String number) {
        return Double.parseDouble(number.replace(this.separator, '.'));
    }

    /// {@return the exact number, as a fraction if it would have many digits}
    ///
    /// @param value the number
    public String format(final double value) {
        final var decimal = BigDecimal.valueOf(value).stripTrailingZeros();
        if (decimal.scale() > MAX_DECIMALS) {
            for (var denominator = 2; denominator <= MAX_DENOMINATOR; denominator++) {
                final var numerator = Math.rint(value * denominator);
                if (numerator != 0 && numerator / denominator == value) {
                    return toText(BigDecimal.valueOf(numerator)) + "/" + denominator;
                }
            }
        }
        return toText(decimal);
    }

    /// {@return the number with at most the given number of digits after the separator}
    ///
    /// Sums of very large numbers may be infinite (∞) or undefined (?).
    ///
    /// @param value    the number
    /// @param decimals the largest number of digits after the separator
    public String formatRounded(final double value, final int decimals) {
        if (Double.isNaN(value)) {
            return "?";
        }
        if (Double.isInfinite(value)) {
            return value < 0 ? "-∞" : "∞";
        }
        return toText(BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP));
    }

    private String toText(final BigDecimal value) {
        return value.signum() == 0 ? "0"
                : value.stripTrailingZeros().toPlainString().replace('.', this.separator);
    }
}
