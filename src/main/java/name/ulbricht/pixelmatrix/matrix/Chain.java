package name.ulbricht.pixelmatrix.matrix;

import java.util.List;

/// The steps applied to an image, one after the other.
///
/// @param steps the steps in the order of calculation
public record Chain(List<Step> steps) {

    /// The chain without steps, which leaves an image unchanged.
    public static final Chain EMPTY = new Chain(List.of());

    /// Copies the list.
    public Chain {
        steps = List.copyOf(steps);
    }

    /// Creates a chain.
    ///
    /// @param steps the steps in the order of calculation
    public Chain(final Step... steps) {
        this(List.of(steps));
    }
}
