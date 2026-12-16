package name.ulbricht.pixelmatrix.matrix;

import java.util.Objects;

import name.ulbricht.pixelmatrix.Messages;

/// Mixes the color channels of each pixel: new R, G, B = matrix × old R, G, B + offsets.
///
/// @param matrix      3 rows for the new R, G, B; 3 columns for the old R, G, B
/// @param redOffset   the number added to R, on the scale 0 to 255
/// @param greenOffset the number added to G, on the scale 0 to 255
/// @param blueOffset  the number added to B, on the scale 0 to 255
/// @param strength    the share of the result, from 0 to 1
/// @param enabled     whether the step takes part in the calculation
public record ColorTransform(Matrix matrix, double redOffset, double greenOffset, double blueOffset,
                             double strength, boolean enabled) implements Step {

    /// Checks the parameters.
    public ColorTransform {
        Objects.requireNonNull(matrix);
        if (matrix.size() != 3) {
            throw new IllegalArgumentException(Messages.format("step.error.color", matrix.size()));
        }
        Numbers.requireFinite(redOffset);
        Numbers.requireFinite(greenOffset);
        Numbers.requireFinite(blueOffset);
        Numbers.requireStrength(strength);
    }

    /// Creates an enabled step with full strength.
    ///
    /// @param matrix      3 rows for the new R, G, B; 3 columns for the old R, G, B
    /// @param redOffset   the number added to R
    /// @param greenOffset the number added to G
    /// @param blueOffset  the number added to B
    public ColorTransform(final Matrix matrix, final double redOffset, final double greenOffset,
            final double blueOffset) {
        this(matrix, redOffset, greenOffset, blueOffset, 1, true);
    }

    @Override
    public ColorTransform withStrength(final double newStrength) {
        return new ColorTransform(this.matrix, this.redOffset, this.greenOffset, this.blueOffset,
                newStrength, this.enabled);
    }

    @Override
    public ColorTransform withEnabled(final boolean newEnabled) {
        return new ColorTransform(this.matrix, this.redOffset, this.greenOffset, this.blueOffset,
                this.strength, newEnabled);
    }
}
