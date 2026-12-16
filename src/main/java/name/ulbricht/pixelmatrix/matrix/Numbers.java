package name.ulbricht.pixelmatrix.matrix;

/// Checks of the numbers in a step.
final class Numbers {

    private Numbers() {
    }

    /// Calculation uses `float`, so a number must be finite as a `float`, too.
    static void requireFinite(final double value, final String name) {
        if (!Float.isFinite((float) value)) {
            throw new IllegalArgumentException("Not a usable " + name + ": " + value);
        }
    }

    static void requireDivisor(final double value) {
        requireFinite(value, "divisor");
        if ((float) value == 0) {
            throw new IllegalArgumentException("The divisor must not be 0");
        }
    }

    static void requireStrength(final double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException("The strength must be between 0 and 1, not " + value);
        }
    }
}
