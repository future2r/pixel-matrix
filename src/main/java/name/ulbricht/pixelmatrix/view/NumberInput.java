package name.ulbricht.pixelmatrix.view;

import java.math.BigDecimal;
import java.util.function.DoublePredicate;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import name.ulbricht.pixelmatrix.matrix.NumberText;

/// The view model of a text field for a number.
///
/// Each valid input takes effect at once. With an invalid one, the last valid number stays in effect.
final class NumberInput {

    private final NumberText format;
    private final DoublePredicate target;
    private final StringProperty text = new SimpleStringProperty(this, "text", "");
    private final ReadOnlyBooleanWrapper valid = new ReadOnlyBooleanWrapper(this, "valid", true);
    private double value;
    private boolean updating;

    /// Creates an input that shows 0.
    ///
    /// @param format reads and writes the number
    /// @param target receives each number the user enters, and returns whether it can be used
    NumberInput(final NumberText format, final DoublePredicate target) {
        this.format = format;
        this.target = target;
        this.updating = true;
        this.text.subscribe(this::changeText);
        reset(0);
    }

    /// The text as the user types it.
    StringProperty textProperty() {
        return this.text;
    }

    /// Whether the text is a number that can be used.
    ReadOnlyBooleanProperty validProperty() {
        return this.valid.getReadOnlyProperty();
    }

    /// Shows a number, whatever was entered before.
    void reset(final double newValue) {
        this.value = newValue;
        this.updating = true;
        this.text.set(this.format.format(newValue));
        this.updating = false;
        this.valid.set(true);
    }

    /// Shows a number that may have changed elsewhere. If it has not, the text stays as it was entered.
    void update(final double newValue) {
        if (newValue != this.value) {
            reset(newValue);
        }
    }

    /// Adds to the number, as if the user had entered the sum.
    void add(final double summand) {
        // a number that cannot be used, such as a divisor of 0, must not stop the mouse wheel
        final var start = this.format.parse(this.text.get()).orElse(this.value);
        this.text.set(this.format.format(
                BigDecimal.valueOf(start).add(BigDecimal.valueOf(summand)).doubleValue()));
    }

    private void changeText(final String newText) {
        if (!this.updating) {
            final var number = this.format.parse(newText);
            this.valid.set(number.isPresent() && accept(number.getAsDouble()));
        }
    }

    private boolean accept(final double newValue) {
        final var oldValue = this.value;
        // first, because the target reports the new number back through update(double)
        this.value = newValue;
        final var accepted = this.target.test(newValue);
        if (!accepted) {
            this.value = oldValue;
        }
        return accepted;
    }
}
