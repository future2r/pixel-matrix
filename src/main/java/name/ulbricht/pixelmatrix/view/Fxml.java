package name.ulbricht.pixelmatrix.view;

import java.io.IOException;
import java.io.UncheckedIOException;

import javafx.fxml.FXMLLoader;

import name.ulbricht.pixelmatrix.Messages;

/// Loads the FXML files of the components that are created in code or used as elements of other FXML files.
final class Fxml {

    private Fxml() {
    }

    /// Fills a component from the FXML file with the name of its class. The component is the root and the controller.
    static void load(final Object component) {
        final var type = component.getClass();
        final var loader = new FXMLLoader(type.getResource(type.getSimpleName() + ".fxml"), Messages.getBundle());
        loader.setRoot(component);
        loader.setController(component);
        try {
            loader.load();
        } catch (final IOException e) {
            // the file is part of the application
            throw new UncheckedIOException(e);
        }
    }
}
