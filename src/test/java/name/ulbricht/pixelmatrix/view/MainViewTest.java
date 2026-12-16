package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.event.EventType;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.TabPane;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/// Operates the content of the main window. JavaFX runs on its headless platform (`test.jvm.options` in the
/// POM), so the tests need no display and open no window.
class MainViewTest {

    private static final int WIDTH = 1100;
    private static final int HEIGHT = 720;

    private static Locale defaultLocale;

    @TempDir
    private Path folder;

    @BeforeAll
    static void startToolkit() throws Exception {
        defaultLocale = Locale.getDefault();
        Locale.setDefault(Locale.US);
        final var started = new CompletableFuture<Void>();
        Platform.setImplicitExit(false);
        Platform.startup(() -> started.complete(null));
        started.get(30, TimeUnit.SECONDS);
    }

    @AfterAll
    static void restoreLocale() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    void withoutImageOnlyTheHintIsVisible() throws Exception {
        onFxThread(() -> {
            final var window = new Window();
            assertTrue(window.root.lookup("#emptyLabel").isVisible());
            assertFalse(window.root.lookup("#zoomBox").isVisible());
            assertTrue(window.menuItem("Close").isDisable());
            assertTrue(window.menuItem("Fit to window").isDisable());
            return null;
        });
    }

    @Test
    void tabsFollowTheImages() throws Exception {
        onFxThread(() -> {
            final var window = new Window();
            window.open(TestImages.write(this.folder, "first.png", 300, 200),
                    TestImages.write(this.folder, "second.png", 4000, 100));
            final var tabs = ((TabPane) window.root.lookup("#tabPane")).getTabs();
            assertEquals(List.of("first.png", "second.png"), tabs.stream().map(tab -> tab.getText()).toList());
            assertEquals("4,000 × 100", window.text("sizeLabel"));

            tabs.getFirst().getTabPane().getSelectionModel().select(0);
            window.layout();
            assertEquals("300 × 200", window.text("sizeLabel"));
            assertEquals("100%", window.text("zoomLabel"));

            window.menuItem("Close").fire();
            window.layout();
            assertEquals(1, tabs.size());
            assertEquals("4,000 × 100", window.text("sizeLabel"));
            window.menuItem("Close").fire();
            assertTrue(window.root.lookup("#emptyLabel").isVisible());
            assertEquals("", window.text("sizeLabel"));
            return null;
        });
    }

    @Test
    void theStatusBarShowsThePixelUnderThePointer() throws Exception {
        onFxThread(() -> {
            final var window = new Window();
            window.open(TestImages.write(this.folder, "image.png", 300, 200));
            final var pane = window.pane();
            window.mouse(MouseEvent.MOUSE_MOVED, pane.getWidth() / 2, pane.getHeight() / 2);
            final var pixel = window.image().pointerProperty().get();
            assertEquals(150, pixel.x(), 1);
            assertEquals("x " + pixel.x() + ", y " + pixel.y(), window.text("positionLabel"));
            assertTrue(window.text("colorLabel").matches("RGB 12[678] 12[678] \\d+"), window.text("colorLabel"));

            window.mouse(MouseEvent.MOUSE_MOVED, 1, 1);
            assertEquals("", window.text("positionLabel"));
            assertEquals("", window.text("colorLabel"));
            return null;
        });
    }

    @Test
    void theMouseMovesAndZooms() throws Exception {
        onFxThread(() -> {
            final var window = new Window();
            window.open(TestImages.write(this.folder, "image.png", 300, 200));
            final var x = window.pane().getWidth() / 2 + 40;
            final var y = window.pane().getHeight() / 2;
            final var before = window.image().getViewport().pixelAt(x, y);
            window.scroll(400, x, y);
            assertTrue(window.image().getViewport().zoom() > 2);
            assertEquals(before, window.image().getViewport().pixelAt(x, y));

            window.mouse(MouseEvent.MOUSE_PRESSED, x, y);
            window.mouse(MouseEvent.MOUSE_DRAGGED, x + 30, y + 10);
            window.mouse(MouseEvent.MOUSE_RELEASED, x + 30, y + 10);
            assertEquals(before, window.image().getViewport().pixelAt(x + 30, y + 10));
            return null;
        });
    }

    @Test
    void sliderAndMenuChangeTheZoom() throws Exception {
        onFxThread(() -> {
            final var window = new Window();
            window.open(TestImages.write(this.folder, "image.png", 300, 200));
            final var slider = (Slider) window.root.lookup("#zoomSlider");
            slider.setValue(3);
            assertEquals(8, window.image().getViewport().zoom(), 1e-9);
            assertEquals("800%", window.text("zoomLabel"));
            window.menuItem("Zoom out").fire();
            assertEquals(6.4, window.image().getViewport().zoom(), 1e-9);
            window.menuItem("Zoom in").fire();
            assertEquals(3, slider.getValue(), 1e-9);
            window.menuItem("Original size").fire();
            assertEquals(0, slider.getValue(), 1e-9);
            window.menuItem("Fit to window").fire();
            assertTrue(window.image().getViewport().zoom() > 2);
            return null;
        });
    }

    /// Writes pictures of the main window for a look at it; see `CLAUDE.md` for the command.
    @Test
    @EnabledIfSystemProperty(named = "shots", matches = ".+")
    void writeScreenshots() throws Exception {
        final var target = Files.createDirectories(Path.of(System.getProperty("shots")));
        onFxThread(() -> {
            final var window = new Window();
            window.save(target.resolve("empty.png"));
            window.open(TestImages.write(this.folder, "small.png", 300, 200),
                    TestImages.write(this.folder, "landscape.png", 6000, 4000));
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
            window.save(target.resolve("fitted.png"));
            window.viewModel.selectedProperty().set(window.viewModel.getImages().getFirst());
            window.image().zoomTo(20);
            window.layout();
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
            window.save(target.resolve("grid.png"));
            return null;
        });
    }

    private static <T> T onFxThread(final Callable<T> action) throws Exception {
        final var result = new CompletableFuture<T>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (final Throwable e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(60, TimeUnit.SECONDS);
    }

    /// The content of the main window in a scene without a stage; files are read at once.
    private static final class Window {

        private final MainViewModel viewModel = new MainViewModel(Runnable::run, Runnable::run);
        private final Parent root;
        private final Scene scene;

        Window() throws IOException {
            this.root = MainView.load(this.viewModel);
            this.scene = new Scene(this.root, WIDTH, HEIGHT);
            layout();
        }

        void layout() {
            this.root.applyCss();
            this.root.layout();
        }

        void open(final Path... files) {
            this.viewModel.open(List.of(files), failures -> {
                throw new AssertionError(failures);
            });
            layout();
        }

        ImageViewModel image() {
            return this.viewModel.selectedProperty().get();
        }

        ImagePane pane() {
            return (ImagePane) this.root.lookup(".image-pane");
        }

        String text(final String id) {
            return ((Label) this.root.lookup("#" + id)).getText();
        }

        MenuItem menuItem(final String text) {
            return ((MenuBar) this.root.lookup("#menuBar")).getMenus().stream()
                    .flatMap(menu -> menu.getItems().stream())
                    .filter(item -> text.equals(item.getText()))
                    .findFirst().orElseThrow();
        }

        void mouse(final EventType<MouseEvent> type, final double x, final double y) {
            final var button = type == MouseEvent.MOUSE_MOVED ? MouseButton.NONE : MouseButton.PRIMARY;
            final var point = pane().localToScene(x, y);
            pane().fireEvent(new MouseEvent(type, point.getX(), point.getY(), x, y, button, 1, false, false, false,
                    false, type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_DRAGGED, false, false, false,
                    false, true, null));
        }

        void scroll(final double delta, final double x, final double y) {
            final var point = pane().localToScene(x, y);
            pane().fireEvent(new ScrollEvent(ScrollEvent.SCROLL, point.getX(), point.getY(), x, y, false, false, false,
                    false, false, false,
                    0, delta, 0, delta, ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                    ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
        }

        void save(final Path file) throws IOException {
            layout();
            final var picture = this.scene.snapshot(new WritableImage(WIDTH, HEIGHT));
            final var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            for (var y = 0; y < HEIGHT; y++) {
                for (var x = 0; x < WIDTH; x++) {
                    image.setRGB(x, y, picture.getPixelReader().getArgb(x, y));
                }
            }
            ImageIO.write(image, "png", file.toFile());
        }
    }
}
