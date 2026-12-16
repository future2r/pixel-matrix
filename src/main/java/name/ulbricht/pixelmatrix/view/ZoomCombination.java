package name.ulbricht.pixelmatrix.view;

import java.util.Set;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

/// The shortcut key together with a character that is on several keys, such as those of the number pad.
///
/// A combination of JavaFX knows only one key and would appear as "Ctrl+DIGIT0" in the menu.
public final class ZoomCombination extends KeyCombination {

    /// Ctrl and the plus sign.
    ///
    /// On some keyboards, such as the US one, the plus sign needs the shift key and the key is the equals sign.
    public static final ZoomCombination PLUS =
            new ZoomCombination("+", Set.of(KeyCode.PLUS, KeyCode.ADD, KeyCode.EQUALS), SHORTCUT_DOWN, SHIFT_ANY);
    /// Ctrl and the minus sign.
    public static final ZoomCombination MINUS =
            new ZoomCombination("-", Set.of(KeyCode.MINUS, KeyCode.SUBTRACT), SHORTCUT_DOWN);
    /// Ctrl and the digit 0.
    public static final ZoomCombination ZERO =
            new ZoomCombination("0", Set.of(KeyCode.DIGIT0, KeyCode.NUMPAD0), SHORTCUT_DOWN);
    /// Ctrl and the digit 1.
    public static final ZoomCombination ONE =
            new ZoomCombination("1", Set.of(KeyCode.DIGIT1, KeyCode.NUMPAD1), SHORTCUT_DOWN);

    private final String character;
    private final Set<KeyCode> keys;

    private ZoomCombination(final String character, final Set<KeyCode> keys, final Modifier... modifiers) {
        super(modifiers);
        this.character = character;
        this.keys = keys;
    }

    @Override
    public boolean match(final KeyEvent event) {
        return this.keys.contains(event.getCode()) && super.match(event);
    }

    @Override
    public String getDisplayText() {
        return super.getDisplayText() + this.character;
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof final ZoomCombination combination && this.keys.equals(combination.keys);
    }

    @Override
    public int hashCode() {
        return this.keys.hashCode();
    }
}
