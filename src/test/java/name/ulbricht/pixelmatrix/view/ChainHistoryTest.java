package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Matrix;

class ChainHistoryTest {

    private long time;
    private final ChainHistory history = new ChainHistory(() -> this.time);

    @Test
    void undoAndRedo() {
        this.history.change(state(1), null);
        this.history.change(state(2), null);
        assertFalse(this.history.redoableProperty().get());
        this.history.undo();
        assertEquals(state(1), current());
        this.history.undo();
        assertEquals(ChainState.EMPTY, current());
        assertFalse(this.history.undoableProperty().get());
        this.history.undo();
        this.history.redo();
        this.history.redo();
        assertEquals(state(2), current());
        assertFalse(this.history.redoableProperty().get());
    }

    @Test
    void aNewChangeRemovesTheUndoneOnes() {
        this.history.change(state(1), null);
        this.history.undo();
        this.history.change(state(2), null);
        assertFalse(this.history.redoableProperty().get());
        this.history.undo();
        assertEquals(ChainState.EMPTY, current());
    }

    @Test
    void quickChangesOfTheSameValueAreUndoneTogether() {
        this.history.change(state(1), "a");
        this.time += ChainHistory.MERGE_TIME.toNanos() - 1;
        this.history.change(state(2), "a");
        this.time += ChainHistory.MERGE_TIME.toNanos() - 1;
        this.history.change(state(3), "a");
        this.history.undo();
        assertEquals(ChainState.EMPTY, current());
    }

    @Test
    void quickChangesBackToTheOldValueLeaveNothingToUndo() {
        this.history.change(state(1), null);
        this.history.change(state(2), "a");
        this.history.change(state(1), "a");
        this.history.undo();
        assertEquals(ChainState.EMPTY, current());
    }

    @Test
    void aChangeAfterTheOldValueStandsAlone() {
        this.history.change(state(1), null);
        this.history.change(state(2), "a");
        this.history.change(state(1), "a");
        this.history.change(state(3), "a");
        this.history.undo();
        assertEquals(state(1), current());
    }

    @Test
    void otherChangesAreUndoneSeparately() {
        this.history.change(state(1), "a");
        this.history.change(state(2), "b");
        this.time += ChainHistory.MERGE_TIME.toNanos();
        this.history.change(state(3), "b");
        this.history.undo();
        assertEquals(state(2), current());
        this.history.undo();
        assertEquals(state(1), current());
        // an undone change is not continued
        this.history.change(state(4), "a");
        this.history.undo();
        assertEquals(state(1), current());
    }

    @Test
    void selectingIsNoChange() {
        final var two = new Chain(state(1).chain().steps().getFirst(), state(2).chain().steps().getFirst());
        this.history.change(new ChainState(two, 0), null);
        this.history.select(1);
        assertEquals(1, current().selected());
        this.history.undo();
        assertEquals(ChainState.EMPTY, current());
        assertFalse(this.history.undoableProperty().get());
        this.history.redo();
        assertEquals(1, current().selected());
        assertTrue(this.history.undoableProperty().get());
    }

    private ChainState current() {
        return this.history.stateProperty().get();
    }

    private static ChainState state(final double value) {
        return new ChainState(new Chain(new Convolution(Matrix.center(3).with(0, 0, value))), 0);
    }
}
