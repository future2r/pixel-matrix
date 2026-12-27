package name.ulbricht.pixelmatrix.matrix;

import java.util.Objects;

/// Calculates each pixel from its neighbors: sum of (neighbor × matrix value) / divisor + offset.
///
/// @param matrix   the weights of the neighbors, placed on the pixels as written
/// @param divisor  the divisor of the sum
/// @param offset   the number added in the end, on the scale 0 to 255
/// @param edge     what the matrix finds outside of the image
/// @param strength the share of the result, from 0 to 1
/// @param enabled  whether the step takes part in the calculation
public record Convolution(Matrix matrix, Divisor divisor, double offset, EdgeMode edge, double strength,
                          boolean enabled) implements Step {

    /// Checks the parameters.
    public Convolution {
        Objects.requireNonNull(matrix);
        Objects.requireNonNull(divisor);
        Objects.requireNonNull(edge);
        Numbers.requireFinite(offset);
        Numbers.requireStrength(strength);
        Numbers.requireDivisor(divisor.valueFor(matrix));
    }

    /// Creates an enabled step with automatic divisor, no offset, repeated edges and full strength.
    ///
    /// @param matrix the weights of the neighbors
    public Convolution(final Matrix matrix) {
        this(matrix, Divisor.AUTOMATIC, 0, EdgeMode.REPEAT, 1, true);
    }

    /// {@return a copy of this step with another matrix}
    ///
    /// @param newMatrix the weights of the neighbors
    public Convolution withMatrix(final Matrix newMatrix) {
        return new Convolution(newMatrix, this.divisor, this.offset, this.edge, this.strength, this.enabled);
    }

    /// {@return a copy of this step with another divisor}
    ///
    /// @param newDivisor the divisor of the sum
    public Convolution withDivisor(final Divisor newDivisor) {
        return new Convolution(this.matrix, newDivisor, this.offset, this.edge, this.strength, this.enabled);
    }

    /// {@return a copy of this step with another offset}
    ///
    /// @param newOffset the number added in the end, on the scale 0 to 255
    public Convolution withOffset(final double newOffset) {
        return new Convolution(this.matrix, this.divisor, newOffset, this.edge, this.strength, this.enabled);
    }

    /// {@return a copy of this step with other edges}
    ///
    /// @param newEdge what the matrix finds outside of the image
    public Convolution withEdge(final EdgeMode newEdge) {
        return new Convolution(this.matrix, this.divisor, this.offset, newEdge, this.strength, this.enabled);
    }

    @Override
    public Convolution withStrength(final double newStrength) {
        return new Convolution(this.matrix, this.divisor, this.offset, this.edge,
                newStrength, this.enabled);
    }

    @Override
    public Convolution withEnabled(final boolean newEnabled) {
        return new Convolution(this.matrix, this.divisor, this.offset, this.edge,
                this.strength, newEnabled);
    }
}
