package name.ulbricht.pixelmatrix.matrix;

import java.util.Objects;

import name.ulbricht.pixelmatrix.Messages;

/// Finds edges in every direction: √(x² + y²) / divisor, with the sums x and y of two matrices.
///
/// @param horizontal the matrix for x, which reacts to changes from left to right
/// @param vertical   the matrix for y, which reacts to changes from top to bottom; of the same size
/// @param divisor    the divisor of both sums, not 0
/// @param edge       what the matrices find outside of the image
/// @param strength   the share of the result, from 0 to 1
/// @param enabled    whether the step takes part in the calculation
public record Gradient(Matrix horizontal, Matrix vertical, double divisor, EdgeMode edge, double strength,
                       boolean enabled) implements Step {

    /// Checks the parameters.
    public Gradient {
        Objects.requireNonNull(horizontal);
        Objects.requireNonNull(vertical);
        Objects.requireNonNull(edge);
        if (horizontal.size() != vertical.size()) {
            throw new IllegalArgumentException(Messages.format("step.error.gradient"));
        }
        Numbers.requireDivisor(divisor);
        Numbers.requireStrength(strength);
    }

    /// Creates an enabled step with divisor 1, repeated edges and full strength.
    ///
    /// @param horizontal the matrix for x
    /// @param vertical   the matrix for y, of the same size
    public Gradient(final Matrix horizontal, final Matrix vertical) {
        this(horizontal, vertical, 1, EdgeMode.REPEAT, 1, true);
    }

    /// {@return a copy of this step with other matrices}
    ///
    /// @param newHorizontal the matrix for x
    /// @param newVertical   the matrix for y, of the same size
    public Gradient withMatrices(final Matrix newHorizontal, final Matrix newVertical) {
        return new Gradient(newHorizontal, newVertical, this.divisor, this.edge, this.strength, this.enabled);
    }

    /// {@return a copy of this step with another divisor}
    ///
    /// @param newDivisor the divisor of both sums, not 0
    public Gradient withDivisor(final double newDivisor) {
        return new Gradient(this.horizontal, this.vertical, newDivisor, this.edge, this.strength, this.enabled);
    }

    /// {@return a copy of this step with other edges}
    ///
    /// @param newEdge what the matrices find outside of the image
    public Gradient withEdge(final EdgeMode newEdge) {
        return new Gradient(this.horizontal, this.vertical, this.divisor, newEdge, this.strength, this.enabled);
    }

    @Override
    public Gradient withStrength(final double newStrength) {
        return new Gradient(this.horizontal, this.vertical, this.divisor, this.edge,
                newStrength, this.enabled);
    }

    @Override
    public Gradient withEnabled(final boolean newEnabled) {
        return new Gradient(this.horizontal, this.vertical, this.divisor, this.edge,
                this.strength, newEnabled);
    }
}
