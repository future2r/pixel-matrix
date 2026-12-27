package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import javafx.application.ColorScheme;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.settings.Appearance;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;
import name.ulbricht.pixelmatrix.settings.Settings.Side;

/// The main window as a whole: its tabs, status bar, menus, tool bar and areas at the sides.
class MainViewTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void withoutImageOnlyTheHintIsVisible() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            assertTrue(window.lookup("#emptyLabel").isVisible());
            assertFalse(window.lookup("#zoomBox").isVisible());
            assertTrue(window.menuItem("Close").isDisable());
            assertTrue(window.menuItem("Fit to window").isDisable());
        });
    }

    @Test
    void tabsFollowTheImages() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            window.open(TestImages.write(this.folder, "first.png", 300, 200),
                    TestImages.write(this.folder, "second.png", 4000, 100));
            final var tabs = ((TabPane) window.lookup("#tabPane")).getTabs();
            assertEquals(List.of("first.png", "second.png"), tabs.stream().map(tab -> tab.getText()).toList());
            assertEquals("4,000 × 100", window.labelText("sizeLabel"));

            tabs.getFirst().getTabPane().getSelectionModel().select(0);
            window.layout();
            assertEquals("300 × 200", window.labelText("sizeLabel"));
            assertEquals("100%", window.labelText("zoomLabel"));

            window.menuItem("Close").fire();
            window.layout();
            assertEquals(1, tabs.size());
            assertEquals("4,000 × 100", window.labelText("sizeLabel"));
            window.menuItem("Close").fire();
            assertTrue(window.lookup("#emptyLabel").isVisible());
            assertEquals("", window.labelText("sizeLabel"));
        });
    }

    @Test
    void theStatusBarShowsThePixelUnderThePointer() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 300, 200));
            window.movePointerToCenter();
            final var pixel = window.image().pointerProperty().get();
            assertEquals(150, pixel.x(), 1);
            assertEquals("x " + pixel.x() + ", y " + pixel.y(), window.labelText("positionLabel"));
            final var color = window.labelText("colorLabel");
            assertTrue(color.matches("RGB 12[678] 12[678] \\d+"), color);

            window.mouse(MouseEvent.MOUSE_MOVED, 1, 1);
            assertEquals("", window.labelText("positionLabel"));
            assertEquals("", window.labelText("colorLabel"));
        });
    }

    @Test
    void theOriginalIsShownWhileTheSpaceBarIsPressed() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            window.pane().requestFocus();
            Events.press(window.pane(), KeyCode.SPACE);
            assertTrue(window.viewModel().originalVisibleProperty().get());
            Events.release(window.pane(), KeyCode.SPACE);
            assertFalse(window.viewModel().originalVisibleProperty().get());
        });
    }

    @Test
    void theOriginalDisappearsWithTheFocusOfTheWindow() throws Exception {
        final var window = FxThread.call(() -> new MainWindow(this.folder));
        final var stage = FxThread.call(() -> {
            final var shown = window.show();
            shown.requestFocus();
            return shown;
        });
        FxThread.run(() -> {
            assertTrue(stage.isFocused());
            window.viewModel().originalVisibleProperty().set(true);
            // on the headless platform, no window loses the focus, so the content moves to one without it
            new Stage().setScene(window.scene());
            assertFalse(window.viewModel().originalVisibleProperty().get());
            stage.close();
        });
    }

    @Test
    void copyAndPaste() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            window.viewModel().getLibrary().add(TestModels.preset("Invert"));
            final var result = window.image().outputProperty().get();
            window.viewModel().originalVisibleProperty().set(true);
            window.menuItem("Copy result").fire();
            window.viewModel().originalVisibleProperty().set(false);
            window.menuItem("Paste image").fire();
            window.layout();
            assertEquals("Pasted image 1", window.image().getName());
            assertEquals(result.argb(12, 7), window.image().getOriginal().argb(12, 7));

            // a text field pastes into itself
            final var search = window.lookup("#searchField");
            search.requestFocus();
            Events.pressWithControl(search, KeyCode.V);
            assertEquals(2, window.viewModel().getImages().size());
            window.pane().requestFocus();
            Events.pressWithControl(window.pane(), KeyCode.V);
            assertEquals(3, window.viewModel().getImages().size());
        });
    }

    @Test
    void toolBarButtonsHaveAPictureAndAHint() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var buttons = window.root().lookupAll(".icon-bar .button").stream().map(Button.class::cast).toList();
            assertEquals(5, buttons.size());
            for (final var button : buttons) {
                assertNotNull(((Region) button.getGraphic()).getShape(), button.getAccessibleText());
                assertNotNull(button.getTooltip(), button.getAccessibleText());
            }
            assertEquals("Open (Ctrl+O)", buttons.getFirst().getTooltip().getText());
        });
    }

    @Test
    void theLaboratoryCanBeHidden() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var items = ((SplitPane) window.lookup("#splitPane")).getItems();
            window.viewModel().laboratoryVisibleProperty().set(false);
            assertEquals(2, items.size());
            window.viewModel().laboratoryVisibleProperty().set(true);
            assertEquals(3, items.size());
        });
    }

    @Test
    void theViewIsRestored() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var library = (Region) window.lookup(".library");
            final var laboratory = (Region) window.lookup(".laboratory");
            assertEquals(280, library.getWidth(), 5);
            assertEquals(345, laboratory.getWidth(), 5);
            final var divider = window.lookup(".split-pane-divider");
            ((SplitPane) window.lookup("#splitPane")).setDividerPosition(0, 0.4);
            window.layout();
            Events.mouse(divider, MouseEvent.MOUSE_RELEASED, 0, 0);
            window.viewModel().laboratoryVisibleProperty().set(false);
            ((CheckMenuItem) window.menuItem("Pixel grid")).setSelected(false);
            window.viewModel().appearanceProperty().set(Appearance.DARK);

            final var next = new MainWindow(this.folder);
            assertEquals(library.getWidth(), ((Region) next.lookup(".library")).getWidth(), 5);
            assertTrue(library.getWidth() > 450);
            assertNull(next.lookup(".laboratory"));
            assertFalse(next.viewModel().gridVisibleProperty().get());
            assertEquals(ColorScheme.DARK, next.scene().getPreferences().getColorScheme());
            next.viewModel().laboratoryVisibleProperty().set(true);
            next.layout();
            assertEquals(345, ((Region) next.lookup(".laboratory")).getWidth(), 5);
        });
    }

    @Test
    void theWidthIsRememberedInTheMiddleOfTheDivider() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            ((SplitPane) window.lookup("#splitPane")).setDividerPosition(0, 0.4);
            Events.mouse(window.lookup(".split-pane-divider > .horizontal-grabber"), MouseEvent.MOUSE_RELEASED, 0, 0);
            assertEquals(0.4 * MainWindow.WIDTH, window.viewModel().getWidth(Side.LIBRARY).orElseThrow(), 5);
        });
    }
}
