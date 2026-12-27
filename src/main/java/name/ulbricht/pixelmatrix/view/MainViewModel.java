package name.ulbricht.pixelmatrix.view;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.Step;
import name.ulbricht.pixelmatrix.preset.PresetLibrary;
import name.ulbricht.pixelmatrix.settings.Appearance;
import name.ulbricht.pixelmatrix.settings.Settings;
import name.ulbricht.pixelmatrix.settings.Settings.Side;

/// The state of the main window: the opened images and the settings of their view.
///
/// All methods are called on the JavaFX thread.
public final class MainViewModel {

    /// The zoom level of the smallest zoom.
    public static final double MIN_ZOOM_LEVEL = toLevel(Viewport.MIN_ZOOM);

    /// The zoom level of the largest zoom.
    public static final double MAX_ZOOM_LEVEL = toLevel(Viewport.MAX_ZOOM);

    private static final double ZOOM_STEP = 1.25;

    private final Threads threads;
    private final Settings settings;
    private final ObservableList<ImageViewModel> images = FXCollections.observableArrayList();
    private final ObservableList<ImageViewModel> readOnlyImages =
            FXCollections.unmodifiableObservableList(this.images);
    private final ObjectProperty<ImageViewModel> selected = new SimpleObjectProperty<>(this, "selected");
    private final BooleanProperty gridVisible = new SimpleBooleanProperty(this, "gridVisible", true);
    private final IntegerProperty loading = new SimpleIntegerProperty(this, "loading");
    private final BooleanProperty originalVisible = new SimpleBooleanProperty(this, "originalVisible");
    private final BooleanProperty laboratoryVisible = new SimpleBooleanProperty(this, "laboratoryVisible", true);
    private final Calculator calculator;
    private final ChainViewModel chain = new ChainViewModel(this.selected);
    private final StepViewModel step = new StepViewModel(this.selected);
    private final LensViewModel lens = new LensViewModel(this.selected);
    private final DoubleProperty zoomLevel = new SimpleDoubleProperty(this, "zoomLevel");
    private final LibraryViewModel library;
    private final ObservableList<Path> recentFiles = FXCollections.observableArrayList();
    private final ObservableList<Path> readOnlyRecentFiles =
            FXCollections.unmodifiableObservableList(this.recentFiles);
    private final BooleanProperty libraryVisible = new SimpleBooleanProperty(this, "libraryVisible", true);
    private final ObjectProperty<Appearance> appearance = new SimpleObjectProperty<>(this, "appearance");
    private final RunningSaves saves = new RunningSaves();
    /// The newest save of each image that is being written.
    private final Map<ImageViewModel, ImageSave> imageSaves = new HashMap<>();
    private int pastedImages;

    /// A running save of an image.
    private static final class ImageSave {

        private final ImageViewModel image;
        private final Chain chain;
        private final SaveTarget target;
        private final Consumer<Optional<String>> onResult;
        /// What waits for its end.
        private Runnable waiting = () -> { };

        ImageSave(final ImageViewModel image, final SaveTarget target, final Consumer<Optional<String>> onResult) {
            this.image = image;
            this.chain = image.getChain().chain();
            this.target = target;
            this.onResult = onResult;
        }
    }

    /// What is needed to deliver the result of an image in the background, even if the image changes in the meantime.
    ///
    /// @param original    the image without steps
    /// @param chain       the chain of the result
    /// @param calculation the last calculation, which may be behind the chain, or `null`
    /// @param type        the engine to use
    private record ResultRequest(PixelImage original, Chain chain, Calculation calculation, EngineType type) {

        PixelImage result() {
            final var isCalculated = this.calculation != null && this.calculation.chain().equals(this.chain);
            return isCalculated ? this.calculation.output() : this.type.create().apply(this.chain, this.original);
        }
    }

    /// Creates a view model with the presets of the user.
    ///
    /// @param settings the stored settings
    public MainViewModel(final Settings settings) {
        this(Threads.create(), settings, new PresetLibrary(PresetLibrary.defaultFolder()));
    }

    /// Creates a view model.
    ///
    /// @param threads  where the work is done
    /// @param settings the stored settings
    /// @param presets  the presets of the user
    MainViewModel(final Threads threads, final Settings settings, final PresetLibrary presets) {
        this.threads = threads;
        this.settings = settings;
        this.recentFiles.setAll(settings.getRecentFiles());
        this.calculator = new Calculator(threads.calculation(), threads.userInterface());
        this.library = new LibraryViewModel(this.selected, this.chain, presets, threads, this.saves);
        restoreView();
        this.calculator.engineTypeProperty().subscribe(_ -> this.images.forEach(ImageViewModel::calculate));
        this.selected.flatMap(ImageViewModel::viewportProperty)
                .subscribe(viewport -> this.zoomLevel.set(viewport == null ? 0 : toLevel(viewport.zoom())));
        this.zoomLevel.subscribe(level -> changeZoom(level.doubleValue()));
    }

    /// Takes over the stored state of the view and stores every change of it.
    private void restoreView() {
        this.gridVisible.set(this.settings.isGridVisible());
        this.libraryVisible.set(this.settings.isVisible(Side.LIBRARY));
        this.laboratoryVisible.set(this.settings.isVisible(Side.LABORATORY));
        this.appearance.set(this.settings.getAppearance());
        engineTypeProperty().set(this.settings.getEngineType());

        this.gridVisible.subscribe((_, visible) -> this.settings.setGridVisible(visible));
        this.libraryVisible.subscribe((_, visible) -> this.settings.setVisible(Side.LIBRARY, visible));
        this.laboratoryVisible.subscribe((_, visible) -> this.settings.setVisible(Side.LABORATORY, visible));
        this.appearance.subscribe((_, selection) -> this.settings.setAppearance(selection));
        engineTypeProperty().subscribe((_, type) -> this.settings.setEngineType(type));
    }

    /// {@return the color scheme}
    public ObjectProperty<Appearance> appearanceProperty() {
        return this.appearance;
    }

    /// {@return the last width of an area at the side of the window, or empty}
    ///
    /// @param side the area
    public OptionalDouble getWidth(final Side side) {
        return this.settings.getWidth(side);
    }

    /// Remembers the width of an area at the side of the window.
    ///
    /// @param side  the area
    /// @param width the width
    public void setWidth(final Side side, final double width) {
        this.settings.setWidth(side, width);
    }

    /// {@return the opened images in the order of their tabs, unmodifiable}
    public ObservableList<ImageViewModel> getImages() {
        return this.readOnlyImages;
    }

    /// {@return the image in the front, `null` if none is open}
    public ObjectProperty<ImageViewModel> selectedProperty() {
        return this.selected;
    }

    /// {@return whether lines separate the pixels at a large zoom}
    public BooleanProperty gridVisibleProperty() {
        return this.gridVisible;
    }

    /// Opens images in the background. A file that is already open comes to the front instead.
    ///
    /// @param files     the files
    /// @param onFailure receives the files that could not be opened, if there are any, after all have been tried
    public void open(final List<Path> files, final Consumer<List<OpenFailure>> onFailure) {
        final var missing = files.stream()
                .map(file -> file.toAbsolutePath().normalize())
                .distinct()
                .filter(file -> !select(file))
                .toList();
        this.loading.set(this.loading.get() + missing.size());
        this.threads.files().execute(() -> read(missing, onFailure));
    }

    private void read(final List<Path> files, final Consumer<List<OpenFailure>> onFailure) {
        final var failures = new ArrayList<OpenFailure>();
        for (final var file : files) {
            try {
                final var image = ImageFiles.read(file);
                this.threads.userInterface().execute(() -> add(file, image));
            } catch (final IOException | OutOfMemoryError e) {
                failures.add(new OpenFailure(file, e));
                if (e instanceof NoSuchFileException) {
                    this.threads.userInterface().execute(() -> forget(file));
                }
            } finally {
                this.threads.userInterface().execute(() -> this.loading.set(this.loading.get() - 1));
            }
        }
        if (!failures.isEmpty()) {
            this.threads.userInterface().execute(() -> onFailure.accept(List.copyOf(failures)));
        }
    }

    private void add(final Path file, final PixelImage original) {
        remember(file);
        // the same file may have been opened twice in quick succession
        if (!select(file)) {
            add(new ImageViewModel(file.getFileName().toString(), file, original, this.calculator));
        }
    }

    private void add(final ImageViewModel image) {
        this.images.add(image);
        this.selected.set(image);
    }

    private boolean select(final Path file) {
        final var open = this.images.stream().filter(image -> image.getFile().equals(Optional.of(file))).findFirst();
        open.ifPresent(this.selected::set);
        return open.isPresent();
    }

    /// Opens a sample image, which is drawn in the background.
    ///
    /// @param sample the sample
    public void open(final SampleImage sample) {
        this.loading.set(this.loading.get() + 1);
        this.threads.files().execute(() -> {
            final var image = sample.create();
            this.threads.userInterface().execute(() -> {
                this.loading.set(this.loading.get() - 1);
                add(new ImageViewModel(Messages.format("sample." + sample), null, image, this.calculator));
            });
        });
    }

    /// Opens an image from the clipboard.
    ///
    /// @param image the image
    public void paste(final PixelImage image) {
        this.pastedImages++;
        add(new ImageViewModel(Messages.format("image.pasted", this.pastedImages), null, image, this.calculator));
    }

    /// {@return the files opened or saved last, the newest one first, unmodifiable}
    public ObservableList<Path> getRecentFiles() {
        return this.readOnlyRecentFiles;
    }

    private void remember(final Path file) {
        this.recentFiles.remove(file);
        this.recentFiles.addFirst(file);
        if (this.recentFiles.size() > Settings.MAX_RECENT_FILES) {
            this.recentFiles.removeLast();
        }
        this.settings.setRecentFiles(this.recentFiles);
    }

    private void forget(final Path file) {
        this.recentFiles.remove(file);
        this.settings.setRecentFiles(this.recentFiles);
    }

    /// Saves the result of an image in the background, with its current chain.
    ///
    /// @param image    the image
    /// @param target   where and how to save it
    /// @param onResult receives the message of a failure, or empty if the image has been saved
    public void save(final ImageViewModel image, final SaveTarget target,
            final Consumer<Optional<String>> onResult) {
        final var request = createRequest(image);
        final var save = new ImageSave(image, target, onResult);
        this.imageSaves.put(image, save);
        this.saves.start();
        this.threads.files().execute(() -> {
            final var failure = write(request, target);
            this.threads.userInterface().execute(
                    () -> this.saves.finish(failure.isEmpty(), () -> finish(save, failure)));
        });
    }

    private void finish(final ImageSave save, final Optional<String> failure) {
        this.imageSaves.remove(save.image, save);
        if (failure.isEmpty()) {
            save.image.markSaved(save.target, save.chain);
            remember(save.target.file());
        }
        save.onResult.accept(failure);
        if (failure.isEmpty()) {
            save.waiting.run();
        }
    }

    private static Optional<String> write(final ResultRequest request, final SaveTarget target) {
        try {
            ImageFiles.write(request.result(), target.file(), target.format(), target.quality());
            return Optional.empty();
        } catch (AccessDeniedException _) {
            return Optional.of(Messages.format("save.failed.denied", target.file()));
        } catch (OutOfMemoryError _) {
            return Optional.of(Messages.format("save.failed.memory", target.file()));
        } catch (final IOException e) {
            return Optional.of(Messages.format("save.failed.other", target.file(), Messages.describe(e)));
        }
    }

    private ResultRequest createRequest(final ImageViewModel image) {
        return new ResultRequest(image.getOriginal(), image.getChain().chain(), image.calculationProperty().get(),
                engineTypeProperty().get());
    }

    /// Delivers the result of the image in the front with its current chain, after a running calculation.
    ///
    /// @param onResult receives the result, or empty if there is not enough memory; not called without an image
    public void requestResult(final Consumer<Optional<PixelImage>> onResult) {
        withSelected(image -> {
            final var request = createRequest(image);
            // also a finished result takes this way, so that several requests are answered in their order
            this.threads.calculation().execute(() -> {
                final var result = tryResult(request);
                this.threads.userInterface().execute(() -> onResult.accept(result));
            });
        });
    }

    private static Optional<PixelImage> tryResult(final ResultRequest request) {
        try {
            return Optional.of(request.result());
        } catch (OutOfMemoryError _) {
            return Optional.empty();
        }
    }

    /// {@return whether an image is being saved with its current chain}
    ///
    /// @param image the image
    public boolean isBeingSaved(final ImageViewModel image) {
        final var save = this.imageSaves.get(image);
        return save != null && save.chain.equals(image.getChain().chain());
    }

    /// Runs an action as soon as the running save of an image has finished; not at all if it fails.
    ///
    /// @param image  the image, which [is being saved][#isBeingSaved(ImageViewModel)]
    /// @param action the action, such as closing the image; it replaces an earlier one
    public void afterSaving(final ImageViewModel image, final Runnable action) {
        this.imageSaves.get(image).waiting = action;
    }

    /// {@return whether images or presets are being saved}
    public boolean isSaving() {
        return this.saves.countProperty().get() > 0;
    }

    /// Runs an action as soon as no image or preset is being saved; not at all if saving fails.
    ///
    /// @param action the action, such as closing the window
    public void afterSaving(final Runnable action) {
        this.saves.afterwards(action);
    }

    /// {@return the images with changes that are neither saved nor being saved, the one in the front first}
    public List<ImageViewModel> getModifiedImages() {
        return this.images.stream().filter(image -> image.modifiedProperty().get() && !isBeingSaved(image))
                .sorted(Comparator.comparing(image -> image != this.selected.get())).toList();
    }

    /// Closes an image. If it was in the front, its neighbor takes its place.
    ///
    /// @param image the image
    public void close(final ImageViewModel image) {
        final var index = this.images.indexOf(image);
        if (index < 0) {
            return;
        }
        if (this.selected.get() == image) {
            final var neighbor = index + 1 < this.images.size() ? index + 1 : index - 1;
            this.selected.set(neighbor < 0 ? null : this.images.get(neighbor));
        }
        this.images.remove(index);
    }

    /// {@return the folder used last in a file dialog, if it still exists}
    public Optional<Path> getLastFolder() {
        return this.settings.getLastFolder().filter(Files::isDirectory);
    }

    /// Remembers the folder of a file selected in a file dialog.
    ///
    /// @param file the file
    public void rememberFolder(final Path file) {
        final var folder = file.toAbsolutePath().getParent();
        if (folder != null) {
            this.settings.setLastFolder(folder);
        }
    }

    /// {@return the zoom of the image in the front as a power of 2: 0 is 100 %, 1 is 200 %, -1 is 50 %}
    ///
    /// Equal distances are equal factors, as a slider needs it. Changes have no effect without an image.
    public DoubleProperty zoomLevelProperty() {
        return this.zoomLevel;
    }

    private void changeZoom(final double level) {
        withSelected(image -> {
            if (level != toLevel(image.getViewport().zoom())) {
                image.zoomTo(Math.pow(2, level));
            }
        });
    }

    private static double toLevel(final double zoom) {
        return Math.log(zoom) / Math.log(2);
    }

    /// Enlarges the image in the front by one step.
    public void zoomIn() {
        withSelected(image -> image.zoomTo(image.getViewport().zoom() * ZOOM_STEP));
    }

    /// Reduces the image in the front by one step.
    public void zoomOut() {
        withSelected(image -> image.zoomTo(image.getViewport().zoom() / ZOOM_STEP));
    }

    /// Fits the image in the front into its view.
    public void fit() {
        withSelected(ImageViewModel::fit);
    }

    /// Shows the image in the front at 100 %.
    public void showOriginalSize() {
        withSelected(image -> image.zoomTo(1));
    }

    private void withSelected(final Consumer<ImageViewModel> action) {
        final var image = this.selected.get();
        if (image != null) {
            action.accept(image);
        }
    }

    /// {@return the size of the image in the front as text, empty without an image}
    public ObservableValue<String> sizeText() {
        return this.selected.map(ImageViewModel::getOriginal)
                .map(image -> Messages.format("status.size", image.width(), image.height())).orElse("");
    }

    /// {@return the position of the pixel under the pointer as text, empty without a pixel}
    public ObservableValue<String> positionText() {
        return this.selected.flatMap(ImageViewModel::pointerProperty)
                .map(pixel -> Messages.format("status.position", pixel.x(), pixel.y())).orElse("");
    }

    /// {@return the color of the pixel under the pointer as text, empty without a pixel}
    public ObservableValue<String> colorText() {
        return this.selected.flatMap(this::pointerColorText).orElse("");
    }

    private ObservableValue<String> pointerColorText(final ImageViewModel image) {
        return shown(image).flatMap(pixels -> image.pointerProperty()
                .map(pixel -> formatColor(pixels.argb(pixel.x(), pixel.y()))));
    }

    private static String formatColor(final int argb) {
        final var alpha = argb >>> 24;
        return Messages.format(alpha == 0xFF ? "status.color" : "status.colorAlpha", argb >> 16 & 0xFF,
                argb >> 8 & 0xFF, argb & 0xFF, alpha);
    }

    /// {@return the zoom of the image in the front as text, empty without an image}
    public ObservableValue<String> zoomText() {
        return this.selected.flatMap(ImageViewModel::viewportProperty)
                .map(viewport -> Messages.format("status.zoomValue", viewport.zoom())).orElse("");
    }

    /// {@return a note about the files that are still being read or written as text, empty if there are none}
    public ObservableValue<String> loadingText() {
        return Bindings.createStringBinding(() -> {
            if (isSaving()) {
                return Messages.format("status.saving");
            }
            return this.loading.get() == 0 ? "" : Messages.format("status.loading", this.loading.get());
        }, this.saves.countProperty(), this.loading);
    }

    /// {@return the picture to show: the result or the original of the image in the front, `null` without an image}
    public ObservableValue<PixelImage> picture() {
        return this.selected.flatMap(this::shown);
    }

    private ObservableValue<PixelImage> shown(final ImageViewModel image) {
        return this.originalVisible.flatMap(original ->
                original ? new SimpleObjectProperty<>(image.getOriginal()) : image.outputProperty());
    }

    /// {@return whether the original is shown instead of the result}
    public BooleanProperty originalVisibleProperty() {
        return this.originalVisible;
    }

    /// {@return whether the area with the chain, the editor and the lens is shown}
    public BooleanProperty laboratoryVisibleProperty() {
        return this.laboratoryVisible;
    }

    /// {@return the engine that applies the chains}
    public ObjectProperty<EngineType> engineTypeProperty() {
        return this.calculator.engineTypeProperty();
    }

    /// {@return whether the library of presets is shown}
    public BooleanProperty libraryVisibleProperty() {
        return this.libraryVisible;
    }

    LibraryViewModel getLibrary() {
        return this.library;
    }

    ChainViewModel getChain() {
        return this.chain;
    }

    StepViewModel getStep() {
        return this.step;
    }

    LensViewModel getLens() {
        return this.lens;
    }

    /// {@return whether the last change of the image in the front can be undone}
    public ObservableValue<Boolean> canUndo() {
        return this.selected.flatMap(ImageViewModel::undoableProperty).orElse(false);
    }

    /// {@return whether an undone change of the image in the front can be repeated}
    public ObservableValue<Boolean> canRedo() {
        return this.selected.flatMap(ImageViewModel::redoableProperty).orElse(false);
    }

    /// Takes back the last change of the image in the front.
    public void undo() {
        withSelected(ImageViewModel::undo);
    }

    /// Repeats the undone change of the image in the front.
    public void redo() {
        withSelected(ImageViewModel::redo);
    }

    /// Lets the lens follow the pointer again.
    public void releasePin() {
        withSelected(ImageViewModel::releasePin);
    }

    /// {@return the time of the last calculation for the image in the front as text, empty without a calculation}
    public ObservableValue<String> timeText() {
        return this.selected.flatMap(MainViewModel::calculationText).orElse("");
    }

    private static ObservableValue<String> calculationText(final ImageViewModel image) {
        return image.outOfMemoryProperty().flatMap(failed -> failed
                ? new SimpleObjectProperty<>(Messages.format("status.outOfMemory"))
                : image.calculationProperty().map(MainViewModel::formatTime));
    }

    private static String formatTime(final Calculation calculation) {
        return calculation.chain().steps().stream().anyMatch(Step::enabled)
                ? Messages.format("status.time", calculation.time().toMillis()) : "";
    }
}
