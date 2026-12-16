package name.ulbricht.pixelmatrix;

import java.io.IOException;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Screen;
import javafx.stage.Stage;

import name.ulbricht.pixelmatrix.settings.Settings;
import name.ulbricht.pixelmatrix.view.MainView;
import name.ulbricht.pixelmatrix.view.MainViewModel;
import name.ulbricht.pixelmatrix.view.WindowPlacement;

/// The JavaFX application of Pixel Matrix; [Main] launches it.
public final class PixelMatrixApp extends Application {

    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 780;
    private static final double MIN_WINDOW_WIDTH = 640;
    private static final double MIN_WINDOW_HEIGHT = 360;

    /// Creates the application; JavaFX calls this before [#start(Stage)].
    public PixelMatrixApp() {
        // all set-up happens in start(Stage)
    }

    @Override
    public void start(final Stage primaryStage) throws IOException {
        // on small or highly scaled screens, leave room for the title bar and the taskbar
        final var settings = new Settings();
        final var screen = Screen.getPrimary().getVisualBounds();
        primaryStage.setScene(new Scene(MainView.load(new MainViewModel(settings)),
                Math.min(WINDOW_WIDTH, screen.getWidth() * 0.9), Math.min(WINDOW_HEIGHT, screen.getHeight() * 0.85)));
        AppIcons.apply(primaryStage);
        primaryStage.setTitle(Messages.format("app.title"));
        primaryStage.setMinWidth(MIN_WINDOW_WIDTH);
        primaryStage.setMinHeight(MIN_WINDOW_HEIGHT);
        WindowPlacement.install(primaryStage, settings);
        primaryStage.show();
    }
}
