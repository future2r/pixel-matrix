package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javafx.css.PseudoClass;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// The controls of the chain, the editor and the lens in the main window.
class LaboratoryViewTest {

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void theListFollowsTheChain() throws Exception {
        FxThread.run(() -> {
            final var window = MainWindow.withImage(this.folder);
            final var chain = window.chain();
            final var selection = ((ListView<?>) window.lookup("#stepList")).getSelectionModel();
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
            window.viewModel().undo();
            assertEquals(0, selection.getSelectedIndex());
        });
    }

    @Test
    void theListAlwaysShowsTheSelectedStep() throws Exception {
        final var list = FxThread.call(() -> {
            final var window = MainWindow.withImage(this.folder);
            window.chain().addGradient();
            window.chain().addColor();
            final var steps = (ListView<?>) window.lookup("#stepList");
            steps.getSelectionModel().clearSelection();
            return steps;
        });
        assertEquals(1, FxThread.call(() -> list.getSelectionModel().getSelectedIndex()));
    }

    @Test
    void theCheckBoxSwitchesAStep() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithConvolution();
            final var box = (CheckBox) window.lookup(".step-cell .check-box");
            assertTrue(box.isSelected());
            box.fire();
            assertFalse(window.image().getChain().chain().steps().getFirst().enabled());
        });
    }

    @Test
    void keysInAMatrixField() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithConvolution();
            final var fields = window.matrixFields();
            assertEquals(9, fields.length);
            fields[0].requestFocus();
            Events.press(fields[0], KeyCode.DOWN);
            assertSame(fields[3], window.scene().getFocusOwner());
            fields[3].setText("12");
            fields[3].end();
            Events.press(fields[3], KeyCode.RIGHT);
            assertSame(fields[4], window.scene().getFocusOwner());
            fields[4].setText("x");
            assertTrue(fields[4].getPseudoClassStates().contains(PseudoClass.getPseudoClass("invalid")));
            Events.pressWithControl(fields[4], KeyCode.Z);
            assertEquals("0", fields[3].getText());
            Events.press(fields[4], KeyCode.SPACE);
            assertFalse(window.viewModel().originalVisibleProperty().get());
        });
    }

    @Test
    void theWheelChangesOnlyTheFieldWithTheFocus() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithConvolution();
            final var stage = window.show();
            stage.requestFocus();
            final var fields = window.matrixFields();
            fields[0].requestFocus();
            Events.scroll(fields[0], 40);
            assertEquals("1", fields[0].getText());
            Events.scrollWithControl(fields[0], -40);
            assertEquals("0.9", fields[0].getText());
            Events.scroll(fields[1], 40);
            assertEquals("0", fields[1].getText());
            stage.close();
        });
    }

    @Test
    void anImpossibleAutomaticDivisorIsNotTicked() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithConvolution();
            final var box = (CheckBox) window.lookup("#automaticBox");
            box.fire();
            final var fields = window.matrixFields();
            fields[0].setText("3" + "0".repeat(38));
            fields[1].setText("3" + "0".repeat(38));
            box.fire();
            assertFalse(box.isSelected());
            assertFalse(window.viewModel().getStep().automaticDivisorProperty().get());
        });
    }

    @Test
    void theLensShowsTheNeighborsOfThePixel() throws Exception {
        FxThread.run(() -> {
            final var window = windowWithConvolution();
            window.movePointerToCenter();
            window.layout();
            final var grid = (GridPane) window.lookup("#cellGrid");
            final var cells = grid.getChildren();
            assertTrue(grid.isVisible());
            assertEquals(9, cells.size());
            assertEquals(List.of(cells.get(4)),
                    cells.stream().filter(cell -> cell.getStyleClass().contains("lens-center")).toList());
            assertEquals(1, GridPane.getColumnIndex(cells.get(4)));
            assertEquals(1, GridPane.getRowIndex(cells.get(4)));

            window.chain().addColor();
            window.layout();
            assertFalse(grid.isVisible());
            assertFalse(window.lookup("#channelBox").isVisible());
        });
    }

    private MainWindow windowWithConvolution() throws IOException {
        final var window = MainWindow.withImage(this.folder);
        window.chain().addConvolution();
        window.layout();
        return window;
    }
}
