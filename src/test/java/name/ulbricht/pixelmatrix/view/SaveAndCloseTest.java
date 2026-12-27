package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javafx.application.Platform;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.image.ImageFormat;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// The questions about unsaved changes when images or the window are closed.
class SaveAndCloseTest {

    @TempDir
    private Path folder;
    /// What the window reads and writes in the background, until a test runs it.
    private final List<Runnable> fileTasks = new ArrayList<>();

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void closingAsksAboutChanges() throws Exception {
        final var target = target("saved.png", ImageFormat.PNG);
        final var window = FxThread.call(() -> new MainWindow(this.folder));
        final var stage = FxThread.call(() -> {
            window.open(TestImages.write(this.folder, "image.png", 30, 20));
            window.viewModel().save(window.image(), target, _ -> { });
            window.chain().addGradient();
            return window.show();
        });
        final var before = Files.readAllBytes(target.file());

        OpenDialog.closeAndPress(stage, "Cancel");
        assertTrue(FxThread.call(stage::isShowing));
        assertTrue(FxThread.call(() -> window.image().modifiedProperty().get()));
        OpenDialog.closeAndPress(stage, "Save");
        assertFalse(FxThread.call(stage::isShowing));
        assertFalse(Arrays.equals(before, Files.readAllBytes(target.file())));
    }

    @Test
    void closingAsksAboutEachChangedImage() throws Exception {
        final var stage = FxThread.call(() -> {
            final var window = new MainWindow(this.folder);
            for (final var name : List.of("first", "second")) {
                window.open(TestImages.write(this.folder, name + ".png", 30, 20));
                window.image().markSaved(target(name + ".bmp", ImageFormat.BMP), Chain.EMPTY);
                window.chain().addGradient();
            }
            return window.show();
        });
        // the image in the front comes first
        OpenDialog.closeAndPress(stage, "Discard");
        assertTrue(FxThread.call(stage::isShowing));
        OpenDialog.press("Save");
        assertFalse(FxThread.call(stage::isShowing));
        assertTrue(Files.exists(this.folder.resolve("first.bmp")));
        assertFalse(Files.exists(this.folder.resolve("second.bmp")));
    }

    @Test
    void changesDuringSavingAreNotLost() throws Exception {
        final var window = windowWithDelayedFiles();
        final var image = FxThread.call(() -> {
            openChangedSample(window, "a.png");
            return window.image();
        });
        final var stage = FxThread.call(window::show);
        OpenDialog.closeAndPress(stage, "Save");
        Platform.runLater(() -> {
            window.chain().addColor();
            runNextFileTask();
        });
        // the next question is about the change made in the meantime
        OpenDialog.press("Cancel");
        assertTrue(FxThread.call(stage::isShowing));
        assertTrue(FxThread.call(() -> image.modifiedProperty().get()));
        OpenDialog.closeAndPress(stage, "Discard");
        assertFalse(FxThread.call(stage::isShowing));
    }

    @Test
    void closingAChangedTabAsksFirst() throws Exception {
        final var window = windowWithDelayedFiles();
        final var stage = FxThread.call(() -> {
            openChangedSample(window, "first.png");
            openChangedSample(window, "second.png");
            return window.show();
        });

        fireClose(window);
        OpenDialog.press("Cancel");
        assertEquals(2, FxThread.call(() -> window.viewModel().getImages().size()));
        fireClose(window);
        OpenDialog.press("Save");
        FxThread.run(() -> {
            assertEquals(2, window.viewModel().getImages().size());
            runNextFileTask();
            assertEquals(1, window.viewModel().getImages().size());
            stage.close();
        });
        assertTrue(Files.exists(this.folder.resolve("second.png")));
    }

    @Test
    void anImageCanBeChangedAndClosedWhileItIsBeingSaved() throws Exception {
        final var window = windowWithDelayedFiles();
        final var stage = FxThread.call(() -> {
            openChangedSample(window, "first.png");
            return window.show();
        });
        fireClose(window);
        OpenDialog.press("Save");
        FxThread.run(() -> window.chain().addColor());
        fireClose(window);
        OpenDialog.press("Discard");
        Platform.runLater(this::runNextFileTask);
        FxThread.run(() -> {
            assertEquals(List.of(), window.viewModel().getImages());
            assertNull(window.image());
            stage.close();
        });
    }

    @Test
    void closingWaitsForTheRunningSave() throws Exception {
        final var window = windowWithDelayedFiles();
        final var target = target("a.png", ImageFormat.PNG);
        final var stage = FxThread.call(() -> {
            for (var i = 0; i < 2; i++) {
                window.viewModel().open(SampleImage.SHAPES);
                runNextFileTask();
                window.chain().addGradient();
            }
            window.viewModel().save(window.image(), target, _ -> { });
            return window.show();
        });
        // a question would keep the image
        fireClose(window);
        FxThread.run(() -> {
            assertEquals(2, window.viewModel().getImages().size());
            runNextFileTask();
            assertEquals(1, window.viewModel().getImages().size());
            window.viewModel().save(window.image(), target, _ -> { });
        });
        OpenDialog.requestClose(stage);
        FxThread.run(() -> {
            assertTrue(stage.isShowing());
            runNextFileTask();
            assertFalse(stage.isShowing());
        });
    }

    private MainWindow windowWithDelayedFiles() throws Exception {
        return FxThread.call(
                () -> new MainWindow(TestModels.create(this.folder, this.fileTasks::add, Runnable::run)));
    }

    private void runNextFileTask() {
        this.fileTasks.removeFirst().run();
    }

    /// Opens a sample that was saved without steps in a file and has a gradient since then.
    private void openChangedSample(final MainWindow window, final String fileName) {
        window.viewModel().open(SampleImage.SHAPES);
        runNextFileTask();
        window.image().markSaved(target(fileName, ImageFormat.PNG), Chain.EMPTY);
        window.chain().addGradient();
    }

    /// Closes the image in the front, without waiting for it: a dialog may appear.
    private static void fireClose(final MainWindow window) {
        Platform.runLater(() -> window.menuItem("Close").fire());
    }

    private SaveTarget target(final String fileName, final ImageFormat format) {
        return new SaveTarget(this.folder.resolve(fileName), format, 1);
    }
}
