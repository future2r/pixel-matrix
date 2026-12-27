package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javafx.css.PseudoClass;
import javafx.geometry.Point2D;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeView;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseEvent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// The controls of the library in the main window, also as the source of dragged presets.
class LibraryViewTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void theSelectedPresetIsAdded() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var tree = presetTree(window);
            final var add = window.lookup("#addButton");
            tree.getSelectionModel().select(1);
            assertEquals("Identity", window.viewModel().getLibrary().selectedProperty().get().name());
            assertTrue(add.isDisabled());
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            assertFalse(add.isDisabled());
            Events.press(tree, KeyCode.ENTER);
            assertEquals(1, window.stepTypes().size());

            // a heading is not a preset
            tree.getSelectionModel().select(0);
            assertTrue(add.isDisabled());
            Events.press(tree, KeyCode.ENTER);
            assertEquals(1, window.stepTypes().size());
        });
    }

    @Test
    void aDoubleClickAddsAPreset() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            final var preset = window.presetCell("Identity");
            preset.getTreeView().getSelectionModel().select(preset.getIndex());
            Events.doubleClick(preset);
            assertEquals(1, window.stepTypes().size());
        });
    }

    @Test
    void theSearchFieldFiltersTheTree() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            ((TextField) window.lookup("#searchField")).setText("sepia");
            assertEquals(2, presetTree(window).getExpandedItemCount());
        });
    }

    @Test
    void aSearchKeepsCollapsedGroups() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var root = presetTree(window).getRoot();
            final var search = window.viewModel().getLibrary().searchProperty();
            root.getChildren().getFirst().setExpanded(false);
            search.set("sharpen");
            assertTrue(root.getChildren().getFirst().isExpanded());
            search.set("");
            assertFalse(root.getChildren().getFirst().isExpanded());
            assertTrue(root.getChildren().get(1).isExpanded());
        });
    }

    @Test
    void aPresetIsRememberedWhileItIsDragged() throws Exception {
        FxThread.run(() -> {
            final var window = new MainWindow(this.folder);
            final var library = window.viewModel().getLibrary();
            final var cell = window.presetCell("Identity");
            // without a real gesture, JavaFX refuses to start dragging after the preset was remembered
            assertThrows(RuntimeException.class, () -> Events.mouse(cell, MouseEvent.DRAG_DETECTED, 0, 0));
            assertEquals("Identity", library.getDragged().orElseThrow().name());
            Events.dragPreset(DragEvent.DRAG_DONE, cell);
            assertEquals(Optional.empty(), library.getDragged());
        });
    }

    @Test
    void aPresetDroppedOnAStepIsInsertedBeforeIt() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithDraggedPreset();
            final var cell = window.root().lookupAll(".step-cell").stream().map(ListCell.class::cast)
                    .filter(step -> step.getIndex() == 1).findFirst().orElseThrow();
            final var dropTarget = PseudoClass.getPseudoClass("drop-target");
            assertTrue(Events.dragPreset(DragEvent.DRAG_OVER, cell).isAccepted());
            assertTrue(cell.getPseudoClassStates().contains(dropTarget));
            Events.dragPreset(DragEvent.DRAG_EXITED, cell);
            assertFalse(cell.getPseudoClassStates().contains(dropTarget));
            assertTrue(Events.dragPreset(DragEvent.DRAG_DROPPED, cell).isDropCompleted());
            assertEquals(List.of("Convolution", "ColorTransform", "Gradient"), window.stepTypes());
        });
    }

    @Test
    void aPresetDroppedOnTheListIsAddedAtTheEnd() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithDraggedPreset();
            window.chain().select(0);
            final var list = window.lookup("#stepList");
            assertTrue(Events.dragPreset(DragEvent.DRAG_OVER, list).isAccepted());
            assertTrue(Events.dragPreset(DragEvent.DRAG_DROPPED, list).isDropCompleted());
            assertEquals(List.of("Convolution", "Gradient", "ColorTransform"), window.stepTypes());
        });
    }

    @Test
    void aPresetDroppedOnTheImageIsAddedAfterTheSelectedStep() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithDraggedPreset();
            window.chain().select(0);
            final var middle = window.pane().localToScene(window.pane().getWidth() / 2, window.pane().getHeight() / 2);
            assertTrue(Events.dragPreset(DragEvent.DRAG_OVER, window.root(), middle).isAccepted());
            assertTrue(Events.dragPreset(DragEvent.DRAG_DROPPED, window.root(), middle).isDropCompleted());
            assertEquals(List.of("Convolution", "ColorTransform", "Gradient"), window.stepTypes());

            final var outside = new Point2D(1, 1);
            assertFalse(Events.dragPreset(DragEvent.DRAG_OVER, window.root(), outside).isAccepted());
        });
    }

    /// A window with a convolution and a gradient, while a color step is being dragged.
    private MainWindow windowWithDraggedPreset() throws IOException {
        final var window = MainWindow.withImage(this.folder);
        window.chain().addConvolution();
        window.chain().addGradient();
        window.layout();
        window.viewModel().getLibrary().setDragged(TestModels.preset("Invert"));
        return window;
    }

    private static TreeView<?> presetTree(final MainWindow window) {
        return (TreeView<?>) window.lookup("#presetTree");
    }
}
