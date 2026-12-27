package name.ulbricht.pixelmatrix.view;

import java.util.function.Predicate;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.stage.WindowEvent;

/// Operates the dialog that is open.
final class OpenDialog {

    private OpenDialog() {
    }

    /// Closes a window and presses a button of the dialog that appears.
    static void closeAndPress(final Stage window, final String text) throws Exception {
        requestClose(window);
        press(text);
    }

    /// Closes a window like the user, without waiting for it: a dialog may appear.
    static void requestClose(final Stage window) {
        Platform.runLater(() -> window.fireEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSE_REQUEST)));
    }

    /// Presses a button of the dialog.
    static void press(final String text) throws Exception {
        FxThread.run(() -> press(pane(DialogPane.class), type -> type.getText().equals(text)));
    }

    /// Presses the button that cancels the dialog, on the JavaFX thread.
    static void cancel(final DialogPane pane) {
        press(pane, type -> type.getButtonData().isCancelButton());
    }

    private static void press(final DialogPane pane, final Predicate<ButtonType> condition) {
        final var type = pane.getButtonTypes().stream().filter(condition).findFirst().orElseThrow();
        ((Button) pane.lookupButton(type)).fire();
    }

    /// The content of the dialog, on the JavaFX thread.
    static <P extends DialogPane> P pane(final Class<P> type) {
        return Window.getWindows().stream().map(window -> window.getScene().getRoot())
                .filter(type::isInstance).map(type::cast).findFirst().orElseThrow();
    }
}
