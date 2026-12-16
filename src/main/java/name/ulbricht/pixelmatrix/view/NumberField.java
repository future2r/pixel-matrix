package name.ulbricht.pixelmatrix.view;

import javafx.css.PseudoClass;
import javafx.scene.control.TextField;
import javafx.scene.input.ScrollEvent;
import javafx.util.Subscription;

/// A text field for a number. Invalid input is marked, and the mouse wheel changes the number while the field has the
/// focus: by 1, or by 0.1 with the Ctrl key.
public final class NumberField extends TextField {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("invalid");

    private NumberInput input;
    private Subscription subscription = Subscription.EMPTY;

    /// Creates a field that is not connected to a number yet.
    public NumberField() {
        getStyleClass().add("number-field");
        addEventHandler(ScrollEvent.SCROLL, this::handleScroll);
    }

    /// Connects the field with its view model.
    void setInput(final NumberInput newInput) {
        if (this.input != null) {
            textProperty().unbindBidirectional(this.input.textProperty());
        }
        this.subscription.unsubscribe();
        this.input = newInput;
        textProperty().bindBidirectional(newInput.textProperty());
        this.subscription = newInput.validProperty().subscribe(valid -> pseudoClassStateChanged(INVALID, !valid));
    }

    private void handleScroll(final ScrollEvent event) {
        if (isFocused() && this.input != null && event.getDeltaY() != 0) {
            this.input.add(Math.signum(event.getDeltaY()) * (event.isControlDown() ? 0.1 : 1));
            event.consume();
        }
    }
}
