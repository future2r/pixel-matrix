package name.ulbricht.pixelmatrix;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

/// The JavaFX application of Pixel Matrix; [Main] launches it.
public final class PixelMatrixApp extends Application {

    private static final double WINDOW_WIDTH = 1100;
    private static final double WINDOW_HEIGHT = 720;

    /// Creates the application; JavaFX calls this before [#start(Stage)].
    public PixelMatrixApp() {
        // all set-up happens in start(Stage)
    }

    @Override
    public void start(final Stage primaryStage) {
        primaryStage.setScene(new Scene(new BorderPane(), WINDOW_WIDTH, WINDOW_HEIGHT));
        primaryStage.setTitle("Pixel Matrix");
        primaryStage.show();
    }
}
