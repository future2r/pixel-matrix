package name.ulbricht.pixelmatrix.matrix;

import java.util.Objects;
import java.util.OptionalDouble;

/// The number a sum of weighted pixels is divided by.
///
/// @param fixed the divisor, or empty to derive it from the matrix
public record Divisor(OptionalDouble fixed) {

    /// The sum of the matrix values, or 1 if that sum is 0: keeps the brightness of the image.
    public static final Divisor AUTOMATIC = new Divisor(OptionalDouble.empty());

    /// Sums closer to 0 are only rounding errors, such as 0.1 + 0.2 - 0.3.
    private static final double ZERO_TOLERANCE = 1e-9;

    /// Checks the divisor.
    public Divisor {
        Objects.requireNonNull(fixed);
        fixed.ifPresent(Numbers::requireDivisor);
    }

    /// {@return a fixed divisor}
    ///
    /// @param value the divisor, finite and not 0
    public static Divisor of(final double value) {
        return new Divisor(OptionalDouble.of(value));
    }

    /// {@return the number to divide by}
    ///
    /// @param matrix the matrix the sum was calculated with
    public double valueFor(final Matrix matrix) {
        if (this.fixed.isPresent()) {
            return this.fixed.getAsDouble();
        }
        final var sum = matrix.sum();
        return Math.abs(sum) < ZERO_TOLERANCE ? 1 : sum;
    }
}
