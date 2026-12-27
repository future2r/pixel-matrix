package name.ulbricht.pixelmatrix.view;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.control.DialogPane;
import javafx.scene.control.MenuBar;
import javafx.scene.control.TreeView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.ImageFormat;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.settings.Appearance;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

/// Writes pictures of the main window; see `CLAUDE.md` for the commands.
class ScreenshotTest {

    /// The time JavaFX gets for drawing.
    private static final Duration DRAWING_TIME = Duration.ofMillis(300);
    private static final Runnable NO_CHANGE = () -> { };

    @TempDir
    private Path folder;

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    /// For a look at the window in the light color scheme with English texts.
    @Test
    @EnabledIfSystemProperty(named = "shots", matches = ".+")
    void writeScreenshots() throws Exception {
        final var target = createTargetFolder();
        final var window = FxThread.call(() -> new MainWindow(this.folder));
        // only a stage makes JavaFX draw regularly; on the headless platform, it does not appear on the screen
        final var stage = FxThread.call(window::show);
        writeImages(window, target);
        writeSteps(window, target);
        writeSamples(window, target);
        writePresets(window, target);
        writeDialogs(window, target);
        FxThread.run(stage::close);
    }

    private void writeImages(final MainWindow window, final Path target) throws Exception {
        save(window, target.resolve("empty.png"), NO_CHANGE);
        final var small = TestImages.write(this.folder, "small.png", 300, 200);
        final var large = TestImages.write(this.folder, "landscape.png", 6000, 4000);
        save(window, target.resolve("fitted.png"), () -> {
            window.open(small, large);
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
        });
    }

    private static void writeSteps(final MainWindow window, final Path target) throws Exception {
        final var chain = window.chain();
        final var step = window.viewModel().getStep();
        save(window, target.resolve("gradient.png"), () -> {
            window.viewModel().selectedProperty().set(window.viewModel().getImages().getFirst());
            window.image().zoomTo(20);
            window.layout();
            window.mouse(MouseEvent.MOUSE_MOVED, 500, 300);
            window.image().togglePin();
            chain.addColor();
            chain.addGradient();
        });
        save(window, target.resolve("convolution7.png"), () -> {
            chain.addConvolution();
            step.sizeProperty().set(7);
            final var inputs = step.fieldsProperty().get().inputs();
            inputs.get(3).textProperty().set("-0.125");
            inputs.get(4).textProperty().set("1/9");
            inputs.get(5).textProperty().set("1,5");
        });
        save(window, target.resolve("convolution3.png"), () -> {
            step.sizeProperty().set(3);
            step.strengthProperty().set(0.6);
        });
        save(window, target.resolve("color.png"), () -> chain.select(0));
    }

    private static void writeSamples(final MainWindow window, final Path target) throws Exception {
        for (final var sample : SampleImage.values()) {
            save(window, target.resolve("sample-" + sample + ".png"), () -> {
                window.viewModel().open(sample);
                window.viewModel().getLibrary().searchProperty().set(sample == SampleImage.COLORS ? "o" : "");
            });
        }
    }

    private static void writePresets(final MainWindow window, final Path target) throws Exception {
        save(window, target.resolve("presets.png"), () -> {
            window.viewModel().selectedProperty().set(window.viewModel().getImages().get(2));
            final var library = window.viewModel().getLibrary();
            library.searchProperty().set("");
            library.add(TestModels.preset("Pencil drawing"));
            library.save("My drawing", library.wholeChain(), _ -> { });
            final var tree = (TreeView<?>) window.lookup("#presetTree");
            tree.scrollTo(tree.getExpandedItemCount() - 1);
        });
    }

    private static void writeDialogs(final MainWindow window, final Path target) throws Exception {
        final var dialogs = new Dialogs(window.root());
        saveDialog(target.resolve("dialog-unsaved.png"), () -> dialogs.askUnsaved("image.png"));
        saveDialog(target.resolve("dialog-quality.png"), () -> dialogs.askQuality(0.9));
        saveDialog(target.resolve("dialog-name.png"), dialogs::askPresetName);
        saveDialog(target.resolve("dialog-about.png"), () -> dialogs.showAbout(new AboutViewModel()));
    }

    /// For a look at the dark color scheme and the German texts.
    @Test
    @EnabledIfSystemProperty(named = "shots", matches = ".+")
    void writeDarkGermanScreenshots() throws Exception {
        final var target = createTargetFolder();
        final var before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            final var window = FxThread.call(() -> new MainWindow(this.folder));
            final var stage = FxThread.call(() -> {
                window.viewModel().appearanceProperty().set(Appearance.DARK);
                return window.show();
            });
            save(window, target.resolve("dark-empty.png"), NO_CHANGE);
            save(window, target.resolve("dark-step.png"), () -> {
                window.viewModel().open(SampleImage.LANDSCAPE);
                window.chain().addColor();
                window.chain().addConvolution();
                window.viewModel().getStep().fieldsProperty().get().inputs().getFirst().textProperty().set("x");
                window.layout();
                window.mouse(MouseEvent.MOUSE_MOVED, 300, 300);
            });
            save(window, target.resolve("dark-gradient.png"), () -> window.chain().addGradient());
            final var dialogs = new Dialogs(window.root());
            saveDialog(target.resolve("dark-dialog.png"), () -> dialogs.askUnsaved("bild.png"));
            saveDialog(target.resolve("dark-about.png"), () -> dialogs.showAbout(new AboutViewModel()));
            saveViewMenu(window, stage, target.resolve("dark-menu.png"));
            FxThread.run(stage::close);
        } finally {
            Locale.setDefault(before);
        }
    }

    /// The picture at the top of `README.md`.
    @Test
    @EnabledIfSystemProperty(named = "screenshot", matches = ".+")
    void writeReadmeScreenshot() throws Exception {
        final var window = FxThread.call(() -> new MainWindow(this.folder));
        final var stage = FxThread.call(() -> {
            final var shown = window.show();
            window.viewModel().open(SampleImage.LANDSCAPE);
            window.viewModel().getLibrary().add(TestModels.preset("Comic"));
            return shown;
        });
        // the first calculations are slow, and the status bar shows the time
        for (var i = 0; i < 20; i++) {
            FxThread.run(window.viewModel()::undo);
            Thread.sleep(100);
            FxThread.run(window.viewModel()::redo);
            Thread.sleep(100);
        }
        save(window, Path.of(System.getProperty("screenshot")), () -> {
            window.chain().select(0);
            window.layout();
            window.mouse(MouseEvent.MOUSE_MOVED, 160, 345);
            window.image().togglePin();
        });
        FxThread.run(stage::close);
    }

    private static Path createTargetFolder() throws IOException {
        return Files.createDirectories(Path.of(System.getProperty("shots")));
    }

    /// Changes the window, lets JavaFX draw it and writes a picture.
    private static void save(final MainWindow window, final Path file, final Runnable change) throws Exception {
        FxThread.run(change::run);
        Thread.sleep(DRAWING_TIME);
        final var picture = FxThread.call(
                () -> window.scene().snapshot(new WritableImage(MainWindow.WIDTH, MainWindow.HEIGHT)));
        final var image = new BufferedImage(MainWindow.WIDTH, MainWindow.HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (var y = 0; y < MainWindow.HEIGHT; y++) {
            for (var x = 0; x < MainWindow.WIDTH; x++) {
                image.setRGB(x, y, picture.getPixelReader().getArgb(x, y));
            }
        }
        ImageIO.write(image, "png", file.toFile());
    }

    /// Writes a picture of a dialog and cancels it.
    private static void saveDialog(final Path file, final Runnable show) throws Exception {
        Platform.runLater(show);
        Thread.sleep(DRAWING_TIME);
        final var picture = FxThread.call(() -> {
            final var pane = OpenDialog.pane(DialogPane.class);
            final var snapshot = pane.getScene().snapshot(null);
            OpenDialog.cancel(pane);
            return snapshot;
        });
        ImageFiles.write(ImageExchange.fromFx(picture), file, ImageFormat.PNG, 1);
    }

    private static void saveViewMenu(final MainWindow window, final Stage stage, final Path file) throws Exception {
        FxThread.run(() -> ((MenuBar) window.lookup("#menuBar")).getMenus().get(2).show());
        Thread.sleep(DRAWING_TIME);
        final var picture = FxThread.call(() -> {
            final var popup = Window.getWindows().stream().filter(other -> other != stage).findFirst().orElseThrow();
            return popup.getScene().snapshot(null);
        });
        ImageFiles.write(ImageExchange.fromFx(picture), file, ImageFormat.PNG, 1);
    }
}
