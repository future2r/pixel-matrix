package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// The commands of the main window that change the zoom: slider, menu and shortcuts.
class ZoomCommandsTest {

    @TempDir
    private Path folder;
    private MainWindow window;
    private Slider slider;

    @BeforeEach
    void openImage() throws Exception {
        InMemoryPreferencesFactory.reset();
        FxThread.run(() -> {
            this.window = new MainWindow(this.folder);
            this.window.open(TestImages.write(this.folder, "image.png", 300, 200));
            this.slider = (Slider) this.window.lookup("#zoomSlider");
        });
    }

    @Test
    void theSliderChangesTheZoom() throws Exception {
        FxThread.run(() -> {
            this.slider.setValue(3);
            assertEquals(8, zoom(), 1e-9);
            assertEquals("800%", this.window.labelText("zoomLabel"));
        });
    }

    @Test
    void theMenuChangesTheZoom() throws Exception {
        FxThread.run(() -> {
            this.slider.setValue(3);
            this.window.menuItem("Zoom out").fire();
            assertEquals(6.4, zoom(), 1e-9);
            this.window.menuItem("Zoom in").fire();
            assertEquals(3, this.slider.getValue(), 1e-9);
            this.window.menuItem("Original size").fire();
            assertEquals(0, this.slider.getValue(), 1e-9);
            this.window.image().zoomTo(0.5);
            this.window.menuItem("Fit to window").fire();
            assertTrue(zoom() > 1);
        });
    }

    @Test
    void theMenuShowsTheShortcuts() throws Exception {
        FxThread.run(() -> {
            assertEquals("Ctrl+1", shortcut("Original size"));
            assertEquals("Ctrl++", shortcut("Zoom in"));
            assertEquals("Ctrl+-", shortcut("Zoom out"));
        });
    }

    @ParameterizedTest
    @EnumSource(names = {"DIGIT1", "NUMPAD1"})
    void keysForTheOriginalSize(final KeyCode code) throws Exception {
        FxThread.run(() -> {
            this.slider.setValue(2);
            Events.pressWithControl(this.window.pane(), code);
            assertEquals(0, this.slider.getValue(), 1e-9);
        });
    }

    @ParameterizedTest
    @EnumSource(names = {"PLUS", "ADD", "EQUALS"})
    void keysThatEnlarge(final KeyCode code) throws Exception {
        FxThread.run(() -> {
            this.window.image().zoomTo(1);
            Events.pressWithControl(this.window.pane(), code);
            assertEquals(1.25, zoom(), 1e-9);
        });
    }

    @Test
    void thePlusSignOfTheUsKeyboardEnlarges() throws Exception {
        FxThread.run(() -> {
            this.window.image().zoomTo(1.25);
            Events.pressWithControlAndShift(this.window.pane(), KeyCode.EQUALS);
            assertEquals(1.5625, zoom(), 1e-9);
        });
    }

    @ParameterizedTest
    @EnumSource(names = {"MINUS", "SUBTRACT"})
    void keysThatReduce(final KeyCode code) throws Exception {
        FxThread.run(() -> {
            this.window.image().zoomTo(1);
            Events.pressWithControl(this.window.pane(), code);
            assertEquals(0.8, zoom(), 1e-9);
        });
    }

    @ParameterizedTest
    @EnumSource(names = {"DIGIT0", "NUMPAD0"})
    void keysThatFit(final KeyCode code) throws Exception {
        FxThread.run(() -> {
            this.window.image().zoomTo(0.5);
            Events.pressWithControl(this.window.pane(), code);
            assertTrue(zoom() > 1);
        });
    }

    private double zoom() {
        return this.window.image().getViewport().zoom();
    }

    private String shortcut(final String menuItem) {
        return this.window.menuItem(menuItem).getAccelerator().getDisplayText();
    }
}
