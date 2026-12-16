package name.ulbricht.pixelmatrix.view;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

/// The chain of an image with its earlier states for undo and redo.
final class ChainHistory {

    /// Changes of the same value within this time after each other are undone together.
    static final Duration MERGE_TIME = Duration.ofSeconds(1);

    private final LongSupplier clock;
    private final ReadOnlyObjectWrapper<ChainState> state =
            new ReadOnlyObjectWrapper<>(this, "state", ChainState.EMPTY);
    private final ReadOnlyBooleanWrapper undoable = new ReadOnlyBooleanWrapper(this, "undoable");
    private final ReadOnlyBooleanWrapper redoable = new ReadOnlyBooleanWrapper(this, "redoable");
    private final Deque<ChainState> earlier = new ArrayDeque<>();
    private final Deque<ChainState> later = new ArrayDeque<>();
    private Object lastValue;
    private long lastTime;

    /// Creates an empty chain.
    ///
    /// @param clock returns the time in nanoseconds
    ChainHistory(final LongSupplier clock) {
        this.clock = clock;
    }

    ReadOnlyObjectProperty<ChainState> stateProperty() {
        return this.state.getReadOnlyProperty();
    }

    ReadOnlyBooleanProperty undoableProperty() {
        return this.undoable.getReadOnlyProperty();
    }

    ReadOnlyBooleanProperty redoableProperty() {
        return this.redoable.getReadOnlyProperty();
    }

    /// Changes the chain.
    ///
    /// @param changed the new state
    /// @param value   identifies the value that is changed; quick changes of the same one count as one change.
    ///                `null` for changes that stand alone
    void change(final ChainState changed, final Object value) {
        if (changed.chain().equals(this.state.get().chain())) {
            select(changed.selected());
            return;
        }
        final var now = this.clock.getAsLong();
        final var merged = value != null && value.equals(this.lastValue)
                && now - this.lastTime < MERGE_TIME.toNanos();
        if (!merged) {
            this.earlier.push(this.state.get());
        }
        this.later.clear();
        this.lastValue = value;
        this.lastTime = now;
        if (changed.chain().equals(this.earlier.element().chain())) {
            // back at the old value, so nothing is left to undo
            this.earlier.pop();
            this.lastValue = null;
        }
        show(changed);
    }

    /// Selects a step, which cannot be undone.
    void select(final int index) {
        if (index != this.state.get().selected()) {
            this.lastValue = null;
            this.state.set(new ChainState(this.state.get().chain(), index));
        }
    }

    void undo() {
        restore(this.earlier, this.later);
    }

    void redo() {
        restore(this.later, this.earlier);
    }

    private void restore(final Deque<ChainState> from, final Deque<ChainState> to) {
        if (!from.isEmpty()) {
            to.push(this.state.get());
            this.lastValue = null;
            show(from.pop());
        }
    }

    private void show(final ChainState shown) {
        this.undoable.set(!this.earlier.isEmpty());
        this.redoable.set(!this.later.isEmpty());
        this.state.set(shown);
    }
}
