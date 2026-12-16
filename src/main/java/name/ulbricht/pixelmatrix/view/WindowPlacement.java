package name.ulbricht.pixelmatrix.view;

import java.util.List;

import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import name.ulbricht.pixelmatrix.settings.Settings;
import name.ulbricht.pixelmatrix.settings.WindowBounds;

/// Shows the main window where it was when the application ended.
public final class WindowPlacement {

    /// This much of the title bar must be on a screen, so the user can move the window.
    private static final double GRIP_WIDTH = 120;
    private static final double GRIP_HEIGHT = 30;
    /// Windows puts the invisible frame of a window beyond the edge of the screen.
    private static final double FRAME = 10;

    private final Stage stage;
    private final Settings settings;
    /// The place of the window while it is neither maximized nor minimized, or `null`.
    private WindowBounds normal;

    private WindowPlacement(final Stage stage, final Settings settings) {
        this.stage = stage;
        this.settings = settings;
    }

    /// Moves a window to its last place, if that is still on a screen, and remembers the place when it is closed.
    ///
    /// @param stage    the window, not shown yet
    /// @param settings the stored settings
    public static void install(final Stage stage, final Settings settings) {
        new WindowPlacement(stage, settings).install();
    }

    private void install() {
        final var screens = Screen.getScreens().stream().map(Screen::getVisualBounds).toList();
        this.settings.getWindowBounds().ifPresent(bounds -> {
            if (isReachable(bounds, screens)) {
                this.stage.setX(bounds.x());
                this.stage.setY(bounds.y());
                this.stage.setWidth(bounds.width());
                this.stage.setHeight(bounds.height());
                this.normal = bounds;
            }
            this.stage.setMaximized(bounds.maximized());
        });
        List.of(this.stage.xProperty(), this.stage.yProperty(), this.stage.widthProperty(),
                this.stage.heightProperty()).forEach(value -> value.subscribe(_ ->
                        // the window may change its size before it says that it is maximized
                        Platform.runLater(this::remember)));
        this.stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, _ -> store());
    }

    static boolean isReachable(final WindowBounds bounds, final List<Rectangle2D> screens) {
        return screens.stream().anyMatch(screen -> {
            final var left = Math.max(bounds.x(), screen.getMinX());
            final var right = Math.min(bounds.x() + bounds.width(), screen.getMaxX());
            return right - left >= GRIP_WIDTH && bounds.y() >= screen.getMinY() - FRAME
                    && bounds.y() + GRIP_HEIGHT <= screen.getMaxY();
        });
    }

    private void remember() {
        if (this.stage.isShowing() && !this.stage.isMaximized() && !this.stage.isIconified()) {
            this.normal = new WindowBounds(this.stage.getX(), this.stage.getY(), this.stage.getWidth(),
                    this.stage.getHeight(), false);
        }
    }

    private void store() {
        if (this.normal != null) {
            this.settings.setWindowBounds(new WindowBounds(this.normal.x(), this.normal.y(), this.normal.width(),
                    this.normal.height(), this.stage.isMaximized()));
        }
    }
}
