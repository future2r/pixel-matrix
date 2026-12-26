package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import javafx.application.ColorScheme;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.ImageFormat;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.preset.BuiltInPresets;
import name.ulbricht.pixelmatrix.settings.Appearance;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;
import name.ulbricht.pixelmatrix.settings.Settings;
import name.ulbricht.pixelmatrix.settings.WindowBounds;

/// Operates the content of the main window. JavaFX runs on its headless platform (`test.jvm.options` in the
/// POM), so the tests need no display and open no window.
class MainViewTest {

    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;

    @TempDir
    private Path folder;

    @BeforeAll
    static void startToolkit() throws Exception {
        final var started = new CompletableFuture<Void>();
        Platform.setImplicitExit(false);
        Platform.startup(() -> started.complete(null));
        started.get(30, TimeUnit.SECONDS);
    }

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void withoutImageOnlyTheHintIsVisible() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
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
            final var window = new Window(this.folder);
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
            final var window = new Window(this.folder);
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
    void anotherImageTakesThePointerAway() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "first.png", 300, 200));
            final var first = window.image();
            window.mouse(MouseEvent.MOUSE_MOVED, window.pane().getWidth() / 2, window.pane().getHeight() / 2);
            assertNotNull(first.pointerProperty().get());
            window.open(TestImages.write(this.folder, "second.png", 300, 200));
            assertNull(first.pointerProperty().get());
            assertNull(first.lensPixelProperty().get());
            return null;
        });
    }

    @Test
    void theMouseMovesAndZooms() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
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
            final var window = new Window(this.folder);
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
            assertEquals("Ctrl+1", window.menuItem("Original size").getAccelerator().getDisplayText());
            for (final var code : List.of(KeyCode.DIGIT1, KeyCode.NUMPAD1)) {
                slider.setValue(2);
                press(window.pane(), code, true);
                assertEquals(0, slider.getValue(), 1e-9);
            }
            for (final var code : List.of(KeyCode.PLUS, KeyCode.ADD, KeyCode.EQUALS)) {
                window.image().zoomTo(1);
                press(window.pane(), code, true);
                assertEquals(1.25, window.image().getViewport().zoom(), 1e-9);
            }
            // the plus sign of the US keyboard
            window.pane().fireEvent(
                    new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.EQUALS, true, true, false, false));
            assertEquals(1.5625, window.image().getViewport().zoom(), 1e-9);
            for (final var code : List.of(KeyCode.MINUS, KeyCode.SUBTRACT)) {
                window.image().zoomTo(1);
                press(window.pane(), code, true);
                assertEquals(0.8, window.image().getViewport().zoom(), 1e-9);
            }
            assertEquals("Ctrl++", window.menuItem("Zoom in").getAccelerator().getDisplayText());
            assertEquals("Ctrl+-", window.menuItem("Zoom out").getAccelerator().getDisplayText());
            for (final var code : List.of(KeyCode.DIGIT0, KeyCode.NUMPAD0)) {
                window.image().zoomTo(0.5);
                press(window.pane(), code, true);
                assertTrue(window.image().getViewport().zoom() > 1);
            }
            window.image().zoomTo(0.5);
            window.menuItem("Fit to window").fire();
            assertTrue(window.image().getViewport().zoom() > 1);
            return null;
        });
    }

    @Test
    void theListFollowsTheChain() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            final var chain = window.viewModel.getChain();
            final var selection = ((ListView<?>) window.root.lookup("#stepList")).getSelectionModel();
            chain.addConvolution();
            chain.addGradient();
            chain.addColor();
            window.layout();
            assertEquals(2, selection.getSelectedIndex());
            chain.remove();
            assertEquals(1, selection.getSelectedIndex());
            assertEquals(1, window.image().getChain().selected());
            selection.select(0);
            assertEquals(0, window.image().getChain().selected());
            chain.moveDown();
            assertEquals(1, selection.getSelectedIndex());
            window.viewModel.undo();
            assertEquals(0, selection.getSelectedIndex());
            return null;
        });
    }

    @Test
    void keysInAMatrixField() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getChain().addConvolution();
            window.layout();
            final var fields = window.root.lookupAll(".matrix-grid > .number-field").toArray(NumberField[]::new);
            assertEquals(9, fields.length);
            fields[0].requestFocus();
            press(fields[0], KeyCode.DOWN, false);
            assertSame(fields[3], window.scene.getFocusOwner());
            fields[3].setText("12");
            fields[3].end();
            press(fields[3], KeyCode.RIGHT, false);
            assertSame(fields[4], window.scene.getFocusOwner());
            fields[4].setText("x");
            assertTrue(fields[4].getPseudoClassStates().contains(PseudoClass.getPseudoClass("invalid")));
            press(fields[4], KeyCode.Z, true);
            assertEquals("0", fields[3].getText());
            press(fields[4], KeyCode.SPACE, false);
            assertFalse(window.viewModel.originalVisibleProperty().get());
            return null;
        });
    }

    @Test
    void anImpossibleAutomaticDivisorIsNotTicked() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getChain().addConvolution();
            window.layout();
            final var box = (CheckBox) window.root.lookup("#automaticBox");
            box.fire();
            final var fields = window.root.lookupAll(".matrix-grid > .number-field").toArray(NumberField[]::new);
            fields[0].setText("3" + "0".repeat(38));
            fields[1].setText("3" + "0".repeat(38));
            box.fire();
            assertFalse(box.isSelected());
            assertFalse(window.viewModel.getStep().automaticDivisorProperty().get());
            return null;
        });
    }

    @Test
    void theWheelChangesOnlyTheFieldWithTheFocus() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getChain().addConvolution();
            window.layout();
            // only in a window, a field can have the focus
            final var stage = new Stage();
            stage.setScene(window.scene);
            stage.show();
            stage.requestFocus();
            final var fields = window.root.lookupAll(".matrix-grid > .number-field").toArray(NumberField[]::new);
            fields[0].requestFocus();
            scroll(fields[0], 40, false);
            assertEquals("1", fields[0].getText());
            scroll(fields[0], -40, true);
            assertEquals("0.9", fields[0].getText());
            scroll(fields[1], 40, false);
            assertEquals("0", fields[1].getText());
            stage.close();
            return null;
        });
    }

    private static void scroll(final Node target, final double delta, final boolean control) {
        target.fireEvent(new ScrollEvent(ScrollEvent.SCROLL, 0, 0, 0, 0, false, control, false, false, false, false,
                0, delta, 0, delta, ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
    }

    @Test
    void pinAndOriginal() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            final var x = window.pane().getWidth() / 2;
            final var y = window.pane().getHeight() / 2;
            window.mouse(MouseEvent.MOUSE_MOVED, x, y);
            window.mouse(MouseEvent.MOUSE_CLICKED, x, y);
            window.layout();
            assertTrue(window.root.lookup(".pin").isVisible());
            window.pane().requestFocus();
            press(window.pane(), KeyCode.SPACE, false);
            assertTrue(window.viewModel.originalVisibleProperty().get());
            window.pane().fireEvent(
                    new KeyEvent(KeyEvent.KEY_RELEASED, "", "", KeyCode.SPACE, false, false, false, false));
            assertFalse(window.viewModel.originalVisibleProperty().get());
            press(window.pane(), KeyCode.ESCAPE, false);
            window.layout();
            assertFalse(window.root.lookup(".pin").isVisible());
            return null;
        });
    }

    @Test
    void theOriginalDisappearsWithTheFocusOfTheWindow() throws Exception {
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            shown.requestFocus();
            return shown;
        });
        onFxThread(() -> {
            assertTrue(stage.isFocused());
            window.viewModel.originalVisibleProperty().set(true);
            // on the headless platform, no window loses the focus, so the content moves to one without it
            new Stage().setScene(window.scene);
            assertFalse(window.viewModel.originalVisibleProperty().get());
            stage.close();
            return null;
        });
    }

    @Test
    void theLaboratoryCanBeHidden() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var items = ((SplitPane) window.root.lookup("#splitPane")).getItems();
            window.viewModel.laboratoryVisibleProperty().set(false);
            assertEquals(2, items.size());
            window.viewModel.laboratoryVisibleProperty().set(true);
            assertEquals(3, items.size());
            return null;
        });
    }

    @Test
    void presetsComeFromTheLibrary() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var tree = (TreeView<?>) window.root.lookup("#presetTree");
            final var add = window.root.lookup("#addButton");
            tree.getSelectionModel().select(1);
            assertEquals("Identity", window.viewModel.getLibrary().selectedProperty().get().name());
            assertTrue(add.isDisabled());
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            assertFalse(add.isDisabled());
            press(tree, KeyCode.ENTER, false);
            assertEquals(1, window.image().getChain().chain().steps().size());

            // a heading is not a preset
            tree.getSelectionModel().select(0);
            assertTrue(add.isDisabled());
            press(tree, KeyCode.ENTER, false);
            assertEquals(1, window.image().getChain().chain().steps().size());
            ((TextField) window.root.lookup("#searchField")).setText("sepia");
            assertEquals(2, tree.getExpandedItemCount());
            return null;
        });
    }

    @Test
    void copyAndPaste() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getLibrary().add(BuiltInPresets.all().stream()
                    .filter(preset -> preset.name().equals("Invert")).findFirst().orElseThrow());
            final var result = window.image().outputProperty().get();
            window.viewModel.originalVisibleProperty().set(true);
            window.menuItem("Copy result").fire();
            window.viewModel.originalVisibleProperty().set(false);
            window.menuItem("Paste image").fire();
            window.layout();
            assertEquals("Pasted image 1", window.image().getName());
            assertEquals(result.argb(12, 7), window.image().getOriginal().argb(12, 7));

            // a text field pastes into itself
            final var search = window.root.lookup("#searchField");
            search.requestFocus();
            press(search, KeyCode.V, true);
            assertEquals(2, window.viewModel.getImages().size());
            window.pane().requestFocus();
            press(window.pane(), KeyCode.V, true);
            assertEquals(3, window.viewModel.getImages().size());
            return null;
        });
    }

    @Test
    void closingAsksAboutChanges() throws Exception {
        final var file = this.folder.resolve("saved.png");
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.save(window.image(), new SaveTarget(file, ImageFormat.PNG, 1), _ -> { });
            window.viewModel.getChain().addGradient();
            return shown;
        });
        final var before = Files.readAllBytes(file);

        answer(stage, "Cancel");
        assertTrue(onFxThread(stage::isShowing));
        assertTrue(onFxThread(() -> window.image().modifiedProperty().get()));
        answer(stage, "Save");
        assertFalse(onFxThread(stage::isShowing));
        assertFalse(Arrays.equals(before, Files.readAllBytes(file)));
    }

    @Test
    void closingAsksAboutEachChangedImage() throws Exception {
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            for (final var name : List.of("first", "second")) {
                window.open(TestImages.write(this.folder, name + ".png", 30, 20));
                window.image().markSaved(new SaveTarget(this.folder.resolve(name + ".bmp"), ImageFormat.BMP, 1),
                        Chain.EMPTY);
                window.viewModel.getChain().addGradient();
            }
            return shown;
        });
        // the image in the front comes first
        answer(stage, "Discard");
        assertTrue(onFxThread(stage::isShowing));
        press(stage, "Save");
        assertFalse(onFxThread(stage::isShowing));
        assertTrue(Files.exists(this.folder.resolve("first.bmp")));
        assertFalse(Files.exists(this.folder.resolve("second.bmp")));
    }

    @Test
    void messagesAppearAlthoughTheirAreaIsHidden() throws Exception {
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            final var dialogs = new Dialogs(window.root.lookup(".library"));
            window.viewModel.libraryVisibleProperty().set(false);
            dialogs.show(AlertType.ERROR, "title", "header", "text");
            return shown;
        });
        press(stage, "OK");
        onFxThread(() -> {
            stage.close();
            return null;
        });
    }

    @Test
    void theExtensionIsAddedToTheWholeName() {
        assertEquals(this.folder.resolve("v1.2.png"), Dialogs.withExtension(this.folder.resolve("v1.2"), "png"));
    }

    @Test
    void changesDuringSavingAreNotLost() throws Exception {
        final var tasks = new ArrayList<Runnable>();
        final var window = onFxThread(() -> new Window(TestModels.create(this.folder, tasks::add, Runnable::run)));
        final var image = onFxThread(() -> {
            window.viewModel.open(SampleImage.SHAPES);
            tasks.removeFirst().run();
            return window.image();
        });
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            image.markSaved(new SaveTarget(this.folder.resolve("a.png"), ImageFormat.PNG, 1), Chain.EMPTY);
            window.viewModel.getChain().addGradient();
            return shown;
        });
        answer(stage, "Save");
        Platform.runLater(() -> {
            window.viewModel.getChain().addColor();
            tasks.removeFirst().run();
        });
        // the next question is about the change made in the meantime
        press(stage, "Cancel");
        assertTrue(onFxThread(stage::isShowing));
        assertTrue(onFxThread(() -> image.modifiedProperty().get()));
        answer(stage, "Discard");
        assertFalse(onFxThread(stage::isShowing));
    }

    @Test
    void closingAChangedTabAsksFirst() throws Exception {
        final var tasks = new ArrayList<Runnable>();
        final var window = onFxThread(() -> new Window(TestModels.create(this.folder, tasks::add, Runnable::run)));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            for (final var name : List.of("first", "second")) {
                window.viewModel.open(SampleImage.SHAPES);
                tasks.removeFirst().run();
                window.image().markSaved(new SaveTarget(this.folder.resolve(name + ".png"), ImageFormat.PNG, 1),
                        Chain.EMPTY);
                window.viewModel.getChain().addGradient();
            }
            return shown;
        });
        final var close = onFxThread(() -> window.menuItem("Close"));

        Platform.runLater(close::fire);
        press(stage, "Cancel");
        assertEquals(2, onFxThread(() -> window.viewModel.getImages().size()));
        Platform.runLater(close::fire);
        press(stage, "Save");
        onFxThread(() -> {
            assertEquals(2, window.viewModel.getImages().size());
            tasks.removeFirst().run();
            assertEquals(1, window.viewModel.getImages().size());
            return null;
        });
        assertTrue(Files.exists(this.folder.resolve("second.png")));

        Platform.runLater(close::fire);
        press(stage, "Save");
        // the image is changed and closed while it is being saved
        onFxThread(() -> {
            window.viewModel.getChain().addColor();
            return null;
        });
        Platform.runLater(close::fire);
        press(stage, "Discard");
        Platform.runLater(() -> tasks.removeFirst().run());
        onFxThread(() -> {
            assertEquals(List.of(), window.viewModel.getImages());
            assertNull(window.image());
            stage.close();
            return null;
        });
    }

    @Test
    void closingWaitsForTheRunningSave() throws Exception {
        final var tasks = new ArrayList<Runnable>();
        final var window = onFxThread(() -> new Window(TestModels.create(this.folder, tasks::add, Runnable::run)));
        final var target = new SaveTarget(this.folder.resolve("a.png"), ImageFormat.PNG, 1);
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            for (var i = 0; i < 2; i++) {
                window.viewModel.open(SampleImage.SHAPES);
                tasks.removeFirst().run();
                window.viewModel.getChain().addGradient();
            }
            window.viewModel.save(window.image(), target, _ -> { });
            return shown;
        });
        // a question would keep the image
        Platform.runLater(window.menuItem("Close")::fire);
        onFxThread(() -> {
            assertEquals(2, window.viewModel.getImages().size());
            tasks.removeFirst().run();
            assertEquals(1, window.viewModel.getImages().size());
            window.viewModel.save(window.image(), target, _ -> { });
            return null;
        });
        Platform.runLater(() -> stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        onFxThread(() -> {
            assertTrue(stage.isShowing());
            tasks.removeFirst().run();
            assertFalse(stage.isShowing());
            return null;
        });
    }

    @Test
    void filesAreFoundInUpperAndLowerCase() {
        assertEquals(List.of("*.jpg", "*.JPG", "*.png", "*.PNG"), Dialogs.anyCasePatterns(List.of("jpg", "png")));
    }

    @Test
    void theLensShowsTheNeighborsOfThePixel() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getChain().addConvolution();
            window.mouse(MouseEvent.MOUSE_MOVED, window.pane().getWidth() / 2, window.pane().getHeight() / 2);
            window.layout();
            final var grid = (GridPane) window.root.lookup("#cellGrid");
            final var cells = grid.getChildren();
            assertTrue(grid.isVisible());
            assertEquals(9, cells.size());
            assertEquals(List.of(cells.get(4)),
                    cells.stream().filter(cell -> cell.getStyleClass().contains("lens-center")).toList());
            assertEquals(1, GridPane.getColumnIndex(cells.get(4)));
            assertEquals(1, GridPane.getRowIndex(cells.get(4)));

            window.viewModel.getChain().addColor();
            window.layout();
            assertFalse(grid.isVisible());
            assertFalse(window.root.lookup("#channelBox").isVisible());
            return null;
        });
    }

    @Test
    void horizontalScrollingKeepsTheImageFitted() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.menuItem("Fit to window").fire();
            final var zoom = window.image().getViewport().zoom();
            window.scroll(40, 0, 10, 10);
            window.image().resizeView(60, 40);
            assertEquals(2, window.image().getViewport().zoom(), 1e-9);
            assertTrue(zoom > 2);
            return null;
        });
    }

    @Test
    void aSearchKeepsCollapsedGroups() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var tree = (TreeView<?>) window.root.lookup("#presetTree");
            tree.getRoot().getChildren().getFirst().setExpanded(false);
            window.viewModel.getLibrary().searchProperty().set("sharpen");
            assertTrue(tree.getRoot().getChildren().getFirst().isExpanded());
            window.viewModel.getLibrary().searchProperty().set("");
            assertFalse(tree.getRoot().getChildren().getFirst().isExpanded());
            assertTrue(tree.getRoot().getChildren().get(1).isExpanded());
            return null;
        });
    }

    @Test
    void theListAlwaysShowsTheSelectedStep() throws Exception {
        final var list = onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel.getChain().addGradient();
            window.viewModel.getChain().addColor();
            final var steps = (ListView<?>) window.root.lookup("#stepList");
            steps.getSelectionModel().clearSelection();
            return steps;
        });
        assertEquals(1, onFxThread(() -> list.getSelectionModel().getSelectedIndex()));
    }

    /// Closes a window and presses a button of the dialog that appears.
    private static void answer(final Stage stage, final String text) throws Exception {
        Platform.runLater(() -> stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST)));
        press(stage, text);
    }

    /// Presses a button of the dialog over a window.
    private static void press(final Stage stage, final String text) throws Exception {
        onFxThread(() -> {
            final var pane = javafx.stage.Window.getWindows().stream().filter(window -> window != stage)
                    .map(window -> window.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
            final var type = pane.getButtonTypes().stream().filter(button -> button.getText().equals(text))
                    .findFirst().orElseThrow();
            ((Button) pane.lookupButton(type)).fire();
            return null;
        });
    }

    @Test
    void theCellsForwardTheirCommands() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            final var preset = window.presetCell("Identity");
            preset.getTreeView().getSelectionModel().select(preset.getIndex());
            preset.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 2, false,
                    false, false, false, false, false, false, false, false, true, null));
            window.layout();
            assertEquals(1, window.image().getChain().chain().steps().size());

            final var box = (CheckBox) window.root.lookup(".step-cell .check-box");
            assertTrue(box.isSelected());
            box.fire();
            assertFalse(window.image().getChain().chain().steps().getFirst().enabled());
            return null;
        });
    }

    @Test
    void presetsAreDroppedOnTheChainAndTheImage() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            final var chain = window.viewModel.getChain();
            chain.addConvolution();
            chain.addGradient();
            window.layout();
            final var library = window.viewModel.getLibrary();
            library.setDragged(BuiltInPresets.all().stream().filter(preset -> preset.name().equals("Invert"))
                    .findFirst().orElseThrow());
            final var dropTarget = PseudoClass.getPseudoClass("drop-target");

            // a cell inserts before its step
            final var cell = window.root.lookupAll(".step-cell").stream().map(ListCell.class::cast)
                    .filter(step -> step.getIndex() == 1).findFirst().orElseThrow();
            assertTrue(drag(DragEvent.DRAG_OVER, cell, 0, 0).isAccepted());
            assertTrue(cell.getPseudoClassStates().contains(dropTarget));
            drag(DragEvent.DRAG_EXITED, cell, 0, 0);
            assertFalse(cell.getPseudoClassStates().contains(dropTarget));
            assertTrue(drag(DragEvent.DRAG_DROPPED, cell, 0, 0).isDropCompleted());
            assertEquals(List.of("Convolution", "ColorTransform", "Gradient"), window.stepTypes());

            // the list and the image add at the end or after the selected step
            final var list = window.root.lookup("#stepList");
            assertTrue(drag(DragEvent.DRAG_OVER, list, 0, 0).isAccepted());
            assertTrue(drag(DragEvent.DRAG_DROPPED, list, 0, 0).isDropCompleted());
            assertEquals(List.of("Convolution", "ColorTransform", "Gradient", "ColorTransform"), window.stepTypes());
            chain.select(0);
            final var middle = window.pane().localToScene(window.pane().getWidth() / 2, window.pane().getHeight() / 2);
            assertTrue(drag(DragEvent.DRAG_OVER, window.root, middle.getX(), middle.getY()).isAccepted());
            assertTrue(drag(DragEvent.DRAG_DROPPED, window.root, middle.getX(), middle.getY()).isDropCompleted());
            assertEquals(List.of("Convolution", "ColorTransform", "ColorTransform", "Gradient", "ColorTransform"),
                    window.stepTypes());
            assertFalse(drag(DragEvent.DRAG_OVER, window.root, 1, 1).isAccepted());
            return null;
        });
    }

    @Test
    void aPresetIsRememberedWhileItIsDragged() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var cell = window.presetCell("Identity");
            // without a real gesture, JavaFX refuses to start dragging after the preset was remembered
            assertThrows(RuntimeException.class, () -> cell.fireEvent(new MouseEvent(MouseEvent.DRAG_DETECTED, 0, 0,
                    0, 0, MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, false, false,
                    false, null)));
            assertEquals("Identity", window.viewModel.getLibrary().getDragged().orElseThrow().name());
            drag(DragEvent.DRAG_DONE, cell, 0, 0);
            assertEquals(Optional.empty(), window.viewModel.getLibrary().getDragged());
            return null;
        });
    }

    /// Sends an event of a dragged preset. The headless platform cannot drag, so the test creates the dragboard.
    private static DragEvent drag(final EventType<DragEvent> type, final Node target, final double x, final double y)
            throws ReflectiveOperationException {
        final var constructor = Dragboard.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        final var peerType = constructor.getParameterTypes()[0];
        final var peer = Proxy.newProxyInstance(peerType.getClassLoader(), new Class<?>[] {peerType},
                (_, method, arguments) -> switch (method.getName()) {
                    case "hasContent" -> arguments[0] == LibraryController.PRESET;
                    case "getTransferModes" -> EnumSet.of(TransferMode.COPY);
                    default -> null;
                });
        final var event = new DragEvent(null, target, type, (Dragboard) constructor.newInstance(peer), x, y, x, y,
                TransferMode.COPY, null, null, null);
        target.fireEvent(event);
        return event;
    }

    @Test
    void theQualityIsRoundedToWholePercents() throws Exception {
        onFxThread(() -> {
            final var pane = new QualityPane(0.9);
            final var slider = (Slider) pane.lookup("#qualitySlider");
            final var label = (Label) pane.lookup("#qualityLabel");
            assertEquals(0.9, pane.getQuality(), 1e-9);
            assertEquals("90 %", label.getText());
            slider.setValue(42.4);
            assertEquals(0.42, pane.getQuality(), 1e-9);
            assertEquals("42 %", label.getText());
            return null;
        });
    }

    @Test
    void theHelpMenuShowsTheDialogAboutTheApplication() throws Exception {
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            window.menuItem("About Pixel Matrix…").fire();
            return shown;
        });
        Thread.sleep(300);
        onFxThread(() -> {
            final var pane = javafx.stage.Window.getWindows().stream().map(other -> other.getScene().getRoot())
                    .filter(AboutPane.class::isInstance).map(AboutPane.class::cast).findFirst().orElseThrow();
            final var dialog = pane.getScene().getWindow();
            assertSame(stage, ((Stage) dialog).getOwner());
            assertEquals("About Pixel Matrix", ((Stage) dialog).getTitle());
            final var about = new AboutViewModel();
            assertEquals(about.getVersionText(), ((Label) pane.lookup("#versionLabel")).getText());
            assertEquals(Runtime.version().toString(), ((Label) pane.lookup("#javaLabel")).getText());
            assertEquals(about.getSystemText(), ((Label) pane.lookup("#systemLabel")).getText());
            assertTrue(pane.getScene().getStylesheets().stream().anyMatch(sheet -> sheet.endsWith("MainView.css")));
            final var close = (Button) pane.lookupButton(pane.getButtonTypes().getFirst());
            assertEquals("Close", close.getText());
            close.fire();
            assertFalse(dialog.isShowing());
            stage.close();
            return null;
        });
    }

    @Test
    void toolBarButtonsHaveAPictureAndAHint() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var buttons = window.root.lookupAll(".icon-bar .button").stream().map(Button.class::cast).toList();
            assertEquals(5, buttons.size());
            for (final var button : buttons) {
                assertNotNull(((Region) button.getGraphic()).getShape(), button.getAccessibleText());
                assertNotNull(button.getTooltip(), button.getAccessibleText());
            }
            assertEquals("Open (Ctrl+O)", buttons.getFirst().getTooltip().getText());
            return null;
        });
    }

    @Test
    void theViewIsRestored() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            final var library = (Region) window.root.lookup(".library");
            final var laboratory = (Region) window.root.lookup(".laboratory");
            assertEquals(280, library.getWidth(), 5);
            assertEquals(345, laboratory.getWidth(), 5);
            final var divider = window.root.lookup(".split-pane-divider");
            ((SplitPane) window.root.lookup("#splitPane")).setDividerPosition(0, 0.4);
            window.layout();
            release(divider);
            window.viewModel.laboratoryVisibleProperty().set(false);
            ((CheckMenuItem) window.menuItem("Pixel grid")).setSelected(false);
            window.viewModel.appearanceProperty().set(Appearance.DARK);

            final var next = new Window(this.folder);
            assertEquals(library.getWidth(), ((Region) next.root.lookup(".library")).getWidth(), 5);
            assertTrue(library.getWidth() > 450);
            assertNull(next.root.lookup(".laboratory"));
            assertFalse(next.viewModel.gridVisibleProperty().get());
            assertEquals(ColorScheme.DARK, next.scene.getPreferences().getColorScheme());
            next.viewModel.laboratoryVisibleProperty().set(true);
            next.layout();
            assertEquals(345, ((Region) next.root.lookup(".laboratory")).getWidth(), 5);
            return null;
        });
    }

    @Test
    void theWidthIsRememberedInTheMiddleOfTheDivider() throws Exception {
        onFxThread(() -> {
            final var window = new Window(this.folder);
            ((SplitPane) window.root.lookup("#splitPane")).setDividerPosition(0, 0.4);
            release(window.root.lookup(".split-pane-divider > .horizontal-grabber"));
            assertEquals(0.4 * WIDTH, window.viewModel.getWidth(Settings.Side.LIBRARY).orElseThrow(), 5);
            return null;
        });
    }

    private static void release(final Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, 0, 0, 0, 0, MouseButton.PRIMARY, 1, false,
                false, false, false, false, false, false, false, false, true, null));
    }

    @Test
    void theWindowReturnsToItsPlace() throws Exception {
        final var first = onFxThread(() -> {
            final var stage = new Stage();
            WindowPlacement.install(stage, new Settings());
            stage.show();
            stage.setX(40);
            stage.setY(30);
            stage.setWidth(500);
            stage.setHeight(400);
            return stage;
        });
        onFxThread(() -> {
            first.hide();
            final var stage = new Stage();
            WindowPlacement.install(stage, new Settings());
            assertEquals(List.of(40.0, 30.0, 500.0, 400.0),
                    List.of(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight()));
            assertFalse(stage.isMaximized());
            return null;
        });
    }

    @Test
    void aMaximizedWindowKeepsItsNormalPlace() throws Exception {
        final var bounds = new WindowBounds(40, 30, 500, 400, true);
        new Settings().setWindowBounds(bounds);
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            WindowPlacement.install(shown, new Settings());
            shown.show();
            return shown;
        });
        onFxThread(() -> {
            assertTrue(stage.isMaximized());
            assertTrue(stage.getWidth() > 500);
            stage.hide();
            assertEquals(Optional.of(bounds), new Settings().getWindowBounds());
            return null;
        });
    }

    /// Writes pictures of the dark color scheme and the German texts.
    @Test
    @EnabledIfSystemProperty(named = "shots", matches = ".+")
    void writeDarkGermanScreenshots() throws Exception {
        final var target = Files.createDirectories(Path.of(System.getProperty("shots")));
        final var before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            final var window = onFxThread(() -> new Window(this.folder));
            final var stage = onFxThread(() -> {
                window.viewModel.appearanceProperty().set(Appearance.DARK);
                final var shown = new Stage();
                shown.setScene(window.scene);
                shown.show();
                return shown;
            });
            window.save(target.resolve("dark-empty.png"), () -> { });
            window.save(target.resolve("dark-step.png"), () -> {
                window.viewModel.open(SampleImage.LANDSCAPE);
                window.viewModel.getChain().addColor();
                window.viewModel.getChain().addConvolution();
                window.viewModel.getStep().fieldsProperty().get().inputs().getFirst().textProperty().set("x");
                window.layout();
                window.mouse(MouseEvent.MOUSE_MOVED, 300, 300);
            });
            window.save(target.resolve("dark-gradient.png"), () -> window.viewModel.getChain().addGradient());
            final var dialogs = new Dialogs(window.root);
            saveDialog(target.resolve("dark-dialog.png"), () -> dialogs.askUnsaved("bild.png"));
            saveDialog(target.resolve("dark-about.png"), () -> dialogs.showAbout(new AboutViewModel()));
            onFxThread(() -> {
                ((MenuBar) window.root.lookup("#menuBar")).getMenus().get(2).show();
                return null;
            });
            Thread.sleep(300);
            final var menu = onFxThread(() -> {
                final var popup = javafx.stage.Window.getWindows().stream().filter(other -> other != stage)
                        .findFirst().orElseThrow();
                return popup.getScene().snapshot(null);
            });
            ImageFiles.write(ImageExchange.fromFx(menu), target.resolve("dark-menu.png"), ImageFormat.PNG, 1);
            onFxThread(() -> {
                stage.close();
                return null;
            });
        } finally {
            Locale.setDefault(before);
        }
    }

    private static void press(final Node target, final KeyCode code, final boolean shortcut) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, shortcut, false, false));
    }

    /// Writes pictures of the main window for a look at it; see `CLAUDE.md` for the command.
    @Test
    @EnabledIfSystemProperty(named = "shots", matches = ".+")
    void writeScreenshots() throws Exception {
        final var target = Files.createDirectories(Path.of(System.getProperty("shots")));
        final var window = onFxThread(() -> new Window(this.folder));
        final var chain = window.viewModel.getChain();
        final var step = window.viewModel.getStep();
        // only a stage makes JavaFX draw regularly; on the headless platform, it does not appear on the screen
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            return shown;
        });
        window.save(target.resolve("empty.png"), () -> { });
        final var small = TestImages.write(this.folder, "small.png", 300, 200);
        final var large = TestImages.write(this.folder, "landscape.png", 6000, 4000);
        window.save(target.resolve("fitted.png"), () -> {
            window.open(small, large);
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
        });
        window.save(target.resolve("gradient.png"), () -> {
            window.viewModel.selectedProperty().set(window.viewModel.getImages().getFirst());
            window.image().zoomTo(20);
            window.layout();
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
            window.image().togglePin();
            chain.addColor();
            chain.addGradient();
        });
        window.save(target.resolve("convolution7.png"), () -> {
            chain.addConvolution();
            step.sizeProperty().set(7);
            step.fieldsProperty().get().inputs().get(3).textProperty().set("-0.125");
            step.fieldsProperty().get().inputs().get(4).textProperty().set("1/9");
            step.fieldsProperty().get().inputs().get(5).textProperty().set("1,5");
        });
        window.save(target.resolve("convolution3.png"), () -> {
            step.sizeProperty().set(3);
            step.strengthProperty().set(0.6);
        });
        window.save(target.resolve("color.png"), () -> chain.select(0));
        for (final var sample : SampleImage.values()) {
            window.save(target.resolve("sample-" + sample + ".png"), () -> {
                window.viewModel.open(sample);
                window.viewModel.getLibrary().searchProperty().set(sample == SampleImage.COLORS ? "o" : "");
            });
        }
        window.save(target.resolve("presets.png"), () -> {
            window.viewModel.selectedProperty().set(window.viewModel.getImages().get(2));
            final var library = window.viewModel.getLibrary();
            library.searchProperty().set("");
            library.add(BuiltInPresets.all().stream().filter(preset -> preset.name().startsWith("Pencil"))
                    .findFirst().orElseThrow());
            library.save("My drawing", library.wholeChain(), _ -> { });
            final var tree = (TreeView<?>) window.root.lookup("#presetTree");
            tree.scrollTo(tree.getExpandedItemCount() - 1);
        });
        final var dialogs = new Dialogs(window.root);
        saveDialog(target.resolve("dialog-unsaved.png"), () -> dialogs.askUnsaved("image.png"));
        saveDialog(target.resolve("dialog-quality.png"), () -> dialogs.askQuality(0.9));
        saveDialog(target.resolve("dialog-name.png"), dialogs::askPresetName);
        saveDialog(target.resolve("dialog-about.png"), () -> dialogs.showAbout(new AboutViewModel()));
        onFxThread(() -> {
            stage.close();
            return null;
        });
    }

    /// Writes the picture at the top of `README.md`; see `CLAUDE.md` for the command.
    @Test
    @EnabledIfSystemProperty(named = "screenshot", matches = ".+")
    void writeReadmeScreenshot() throws Exception {
        final var window = onFxThread(() -> new Window(this.folder));
        final var stage = onFxThread(() -> {
            final var shown = new Stage();
            shown.setScene(window.scene);
            shown.show();
            window.viewModel.open(SampleImage.LANDSCAPE);
            window.viewModel.getLibrary().add(BuiltInPresets.all().stream()
                    .filter(preset -> preset.name().equals("Comic")).findFirst().orElseThrow());
            return shown;
        });
        // the first calculations are slow, and the status bar shows the time
        for (var i = 0; i < 20; i++) {
            onFxThread(() -> {
                window.viewModel.undo();
                return null;
            });
            Thread.sleep(100);
            onFxThread(() -> {
                window.viewModel.redo();
                return null;
            });
            Thread.sleep(100);
        }
        window.save(Path.of(System.getProperty("screenshot")), () -> {
            window.viewModel.getChain().select(0);
            window.layout();
            window.mouse(MouseEvent.MOUSE_MOVED, 160, 345);
            window.image().togglePin();
        });
        onFxThread(() -> {
            stage.close();
            return null;
        });
    }

    private static void saveDialog(final Path file, final Runnable show) throws Exception {
        Platform.runLater(show);
        Thread.sleep(300);
        final var picture = onFxThread(() -> {
            final var pane = javafx.stage.Window.getWindows().stream().map(window -> window.getScene().getRoot())
                    .filter(DialogPane.class::isInstance).map(DialogPane.class::cast).findFirst().orElseThrow();
            final var snapshot = pane.getScene().snapshot(null);
            final var cancel = pane.getButtonTypes().stream().filter(type -> type.getButtonData().isCancelButton())
                    .findFirst().orElseThrow();
            ((Button) pane.lookupButton(cancel)).fire();
            return snapshot;
        });
        ImageFiles.write(ImageExchange.fromFx(picture), file, ImageFormat.PNG, 1);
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

        private final MainViewModel viewModel;
        private final Parent root;
        private final Scene scene;

        Window(final Path folder) throws IOException {
            this(TestModels.create(folder));
        }

        Window(final MainViewModel viewModel) throws IOException {
            this.viewModel = viewModel;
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

        TreeCell<?> presetCell(final String name) {
            return this.root.lookupAll(".library .tree-cell").stream().map(cell -> (TreeCell<?>) cell)
                    .filter(cell -> name.equals(cell.getText())).findFirst().orElseThrow();
        }

        List<String> stepTypes() {
            return image().getChain().chain().steps().stream().map(step -> step.getClass().getSimpleName()).toList();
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
            scroll(0, delta, x, y);
        }

        void scroll(final double horizontal, final double delta, final double x, final double y) {
            final var point = pane().localToScene(x, y);
            pane().fireEvent(new ScrollEvent(ScrollEvent.SCROLL, point.getX(), point.getY(), x, y, false, false, false,
                    false, false, false,
                    horizontal, delta, horizontal, delta, ScrollEvent.HorizontalTextScrollUnits.NONE, 0,
                    ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
        }

        /// Changes the window, lets JavaFX draw it and writes a picture.
        void save(final Path file, final Runnable change) throws Exception {
            onFxThread(() -> {
                change.run();
                return null;
            });
            Thread.sleep(300);
            final var picture = onFxThread(() -> this.scene.snapshot(new WritableImage(WIDTH, HEIGHT)));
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
