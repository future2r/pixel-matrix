package name.ulbricht.pixelmatrix.matrix;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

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

    /// {@return a copy of this chain with one step replaced}
    ///
    /// @param index the position of the step
    /// @param step  the new step
    public Chain with(final int index, final Step step) {
        return changed(list -> list.set(index, step));
    }

    /// {@return a copy of this chain with one more step}
    ///
    /// @param index the position of the new step, at most the number of steps
    /// @param step  the new step
    public Chain inserted(final int index, final Step step) {
        return changed(list -> list.add(index, step));
    }

    /// {@return a copy of this chain with the steps of another one in between}
    ///
    /// @param index the position of the first new step, at most the number of steps
    /// @param chain the new steps
    public Chain inserted(final int index, final Chain chain) {
        return changed(list -> list.addAll(index, chain.steps));
    }

    /// {@return a copy of this chain without one of its steps}
    ///
    /// @param index the position of the step
    public Chain removed(final int index) {
        return changed(list -> list.remove(index));
    }

    /// {@return a copy of this chain with one step at another position}
    ///
    /// @param from the position of the step
    /// @param to   its position in the new chain
    public Chain moved(final int from, final int to) {
        return changed(list -> list.add(to, list.remove(from)));
    }

    private Chain changed(final Consumer<List<Step>> change) {
        final var changed = new ArrayList<>(this.steps);
        change.accept(changed);
        return new Chain(changed);
    }
}
