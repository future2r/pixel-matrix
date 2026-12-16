package name.ulbricht.pixelmatrix.view;

import java.io.IOException;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import name.ulbricht.pixelmatrix.Messages;

/// Loads the content of the main window.
public final class MainView {

    private MainView() {
    }

    /// Loads the main view from its FXML file.
    ///
    /// @param viewModel the state to show
    /// @return the root node
    /// @throws IOException if the FXML file cannot be loaded
    public static Parent load(final MainViewModel viewModel) throws IOException {
        final var loader = new FXMLLoader(MainView.class.getResource("MainView.fxml"), Messages.getBundle());
        loader.setControllerFactory(type -> createController(type, viewModel));
        return loader.load();
    }

    private static Object createController(final Class<?> type, final MainViewModel viewModel) {
        if (type == ChainController.class) {
            return new ChainController(viewModel.getChain(), viewModel.getLibrary());
        }
        if (type == LibraryController.class) {
            return new LibraryController(viewModel);
        }
        if (type == StepController.class) {
            return new StepController(viewModel.getStep());
        }
        if (type == LensController.class) {
            return new LensController(viewModel.getLens());
        }
        return new MainViewController(viewModel);
    }
}
