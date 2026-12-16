package name.ulbricht.pixelmatrix.view;

import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;

/// Counts the files that are being written in the background, so that the window is not closed too early.
///
/// All methods are called on the JavaFX thread.
final class RunningSaves {

    private final ReadOnlyIntegerWrapper count = new ReadOnlyIntegerWrapper(this, "count");
    /// What waits for the end of saving, or `null`.
    private Runnable waiting;

    /// The number of files that are being written.
    ReadOnlyIntegerProperty countProperty() {
        return this.count.getReadOnlyProperty();
    }

    void start() {
        this.count.set(this.count.get() + 1);
    }

    /// Ends what [#start()] has started.
    ///
    /// @param successful whether the file was written; if not, nothing waits for the end of saving any longer
    /// @param report     tells the user about the result
    void finish(final boolean successful, final Runnable report) {
        this.count.set(this.count.get() - 1);
        if (!successful) {
            this.waiting = null;
        }
        report.run();
        if (this.count.get() == 0 && this.waiting != null) {
            final var action = this.waiting;
            this.waiting = null;
            action.run();
        }
    }

    /// Runs an action as soon as nothing is being written; not at all if that fails.
    void afterwards(final Runnable action) {
        if (this.count.get() == 0) {
            action.run();
        } else {
            this.waiting = action;
        }
    }
}
