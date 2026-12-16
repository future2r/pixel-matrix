package name.ulbricht.pixelmatrix.view;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

/// The shortcut key together with a digit. A combination of JavaFX would appear as "Ctrl+DIGIT0" in the menu.
final class DigitCombination extends KeyCombination {

    private final KeyCode digit;

    /// Creates a combination.
    ///
    /// @param digit the key of the digit
    DigitCombination(final KeyCode digit) {
        super(SHORTCUT_DOWN);
        this.digit = digit;
    }

    @Override
    public boolean match(final KeyEvent event) {
        return event.getCode() == this.digit && super.match(event);
    }

    @Override
    public String getDisplayText() {
        return super.getDisplayText() + this.digit.getName();
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof final DigitCombination combination && this.digit == combination.digit;
    }

    @Override
    public int hashCode() {
        return this.digit.hashCode();
    }
}
