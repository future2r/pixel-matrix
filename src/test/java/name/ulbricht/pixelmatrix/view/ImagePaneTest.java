package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import javafx.geometry.Point2D;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// Moving, zooming and pinning in the image pane of the main window.
class ImagePaneTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void anotherImageTakesThePointerAway() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            window.open(TestImages.write(this.folder, "first.png", 300, 200));
            final var first = window.image();
            window.movePointerToCenter();
            assertNotNull(first.pointerProperty().get());
            window.open(TestImages.write(this.folder, "second.png", 300, 200));
            assertNull(first.pointerProperty().get());
            assertNull(first.lensPixelProperty().get());
        });
    }

    @Test
    void theMouseMovesAndZooms() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 300, 200));
            final var x = window.pane().getWidth() / 2 + 40;
            final var y = window.pane().getHeight() / 2;
            final var before = window.image().getViewport().pixelAt(x, y);
            Events.scroll(window.pane(), new Point2D(x, y), new Point2D(0, 400));
            assertTrue(window.image().getViewport().zoom() > 2);
            assertEquals(before, window.image().getViewport().pixelAt(x, y));

            window.mouse(MouseEvent.MOUSE_PRESSED, x, y);
            window.mouse(MouseEvent.MOUSE_DRAGGED, x + 30, y + 10);
            window.mouse(MouseEvent.MOUSE_RELEASED, x + 30, y + 10);
            assertEquals(before, window.image().getViewport().pixelAt(x + 30, y + 10));
        });
    }

    @Test
    void horizontalScrollingKeepsTheImageFitted() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            window.menuItem("Fit to window").fire();
            final var zoom = window.image().getViewport().zoom();
            Events.scroll(window.pane(), new Point2D(10, 10), new Point2D(40, 0));
            window.image().resizeView(60, 40);
            assertEquals(2, window.image().getViewport().zoom(), 1e-9);
            assertTrue(zoom > 2);
        });
    }

    @Test
    void aClickPinsThePixelAndEscapeReleasesIt() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            window.movePointerToCenter();
            window.mouse(MouseEvent.MOUSE_CLICKED, window.pane().getWidth() / 2, window.pane().getHeight() / 2);
            window.layout();
            assertTrue(window.lookup(".pin").isVisible());
            Events.press(window.pane(), KeyCode.ESCAPE);
            window.layout();
            assertFalse(window.lookup(".pin").isVisible());
        });
    }
}
