package name.ulbricht.pixelmatrix.matrix;

import name.ulbricht.pixelmatrix.Messages;

/// Checks of the numbers in a step. Their messages reach the user through damaged presets.
final class Numbers {

    private Numbers() {
    }

    /// Calculation uses `float`, so a number must be finite as a `float`, too.
    static void requireFinite(final double value) {
        if (!Float.isFinite((float) value)) {
            throw new IllegalArgumentException(Messages.format("step.error.number", Double.toString(value)));
        }
    }

    static void requireDivisor(final double value) {
        requireFinite(value);
        if ((float) value == 0) {
            throw new IllegalArgumentException(Messages.format("step.error.divisor"));
        }
    }

    static void requireStrength(final double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(Messages.format("step.error.strength"));
        }
    }
}
