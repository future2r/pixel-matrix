package name.ulbricht.pixelmatrix.view;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The state of the main window: the opened images and the settings of their view.
///
/// All methods are called on the JavaFX thread.
public final class MainViewModel {

    /// The zoom level of the smallest zoom.
    public static final double MIN_ZOOM_LEVEL = toLevel(Viewport.MIN_ZOOM);

    /// The zoom level of the largest zoom.
    public static final double MAX_ZOOM_LEVEL = toLevel(Viewport.MAX_ZOOM);

    private static final double ZOOM_STEP = 1.25;

    private final Executor background;
    private final Executor userInterface;
    private final ObservableList<ImageViewModel> images = FXCollections.observableArrayList();
    private final ObservableList<ImageViewModel> readOnlyImages =
            FXCollections.unmodifiableObservableList(this.images);
    private final ObjectProperty<ImageViewModel> selected = new SimpleObjectProperty<>(this, "selected");
    private final BooleanProperty gridVisible = new SimpleBooleanProperty(this, "gridVisible", true);
    private final ReadOnlyIntegerWrapper loading = new ReadOnlyIntegerWrapper(this, "loading");
    private final BooleanProperty originalVisible = new SimpleBooleanProperty(this, "originalVisible");
    private final BooleanProperty laboratoryVisible = new SimpleBooleanProperty(this, "laboratoryVisible", true);
    private final Calculator calculator;
    private final ChainViewModel chain = new ChainViewModel(this.selected);
    private final StepViewModel step = new StepViewModel(this.selected);
    private final LensViewModel lens = new LensViewModel(this.selected);
    private final DoubleProperty zoomLevel = new SimpleDoubleProperty(this, "zoomLevel");
    private Path lastFolder;

    /// Creates a view model that reads files and calculates in the background.
    public MainViewModel() {
        this(singleThread("image-reader"), singleThread("calculator"), Platform::runLater);
    }

    /// Creates a view model.
    ///
    /// @param background    reads the files, one after the other
    /// @param calculation   applies the chains, one after the other
    /// @param userInterface runs changes of the state on the JavaFX thread
    MainViewModel(final Executor background, final Executor calculation, final Executor userInterface) {
        this.background = background;
        this.userInterface = userInterface;
        this.calculator = new Calculator(calculation, userInterface);
        this.calculator.engineTypeProperty().subscribe(_ -> this.images.forEach(ImageViewModel::calculate));
        this.selected.flatMap(ImageViewModel::viewportProperty)
                .subscribe(viewport -> this.zoomLevel.set(viewport == null ? 0 : toLevel(viewport.zoom())));
        this.zoomLevel.subscribe(level -> changeZoom(level.doubleValue()));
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

    /// {@return the number of files that are still being read}
    public ReadOnlyIntegerProperty loadingProperty() {
        return this.loading.getReadOnlyProperty();
    }

    /// Opens images in the background. A file that is already open comes to the front instead.
    ///
    /// @param files     the files
    /// @param onFailure receives the files that could not be opened, if there are any, after all have been tried
    public void open(final List<Path> files, final Consumer<List<OpenFailure>> onFailure) {
        if (!files.isEmpty()) {
            this.lastFolder = files.getFirst().toAbsolutePath().getParent();
        }
        final var missing = files.stream()
                .map(file -> file.toAbsolutePath().normalize())
                .distinct()
                .filter(file -> !select(file))
                .toList();
        this.loading.set(this.loading.get() + missing.size());
        this.background.execute(() -> read(missing, onFailure));
    }

    private void read(final List<Path> files, final Consumer<List<OpenFailure>> onFailure) {
        final var failures = new ArrayList<OpenFailure>();
        for (final var file : files) {
            try {
                final var image = ImageFiles.read(file);
                this.userInterface.execute(() -> add(file, image));
            } catch (final IOException | OutOfMemoryError e) {
                failures.add(new OpenFailure(file, e));
            } finally {
                this.userInterface.execute(() -> this.loading.set(this.loading.get() - 1));
            }
        }
        if (!failures.isEmpty()) {
            this.userInterface.execute(() -> onFailure.accept(List.copyOf(failures)));
        }
    }

    private void add(final Path file, final PixelImage original) {
        // the same file may have been opened twice in quick succession
        if (!select(file)) {
            final var image = new ImageViewModel(file, original, this.calculator);
            this.images.add(image);
            this.selected.set(image);
        }
    }

    private boolean select(final Path file) {
        final var open = this.images.stream().filter(image -> image.getFile().equals(file)).findFirst();
        open.ifPresent(this.selected::set);
        return open.isPresent();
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

    /// Closes the image in the front, if there is one.
    public void closeSelected() {
        withSelected(this::close);
    }

    /// {@return the folder of the files opened last, or empty}
    public Optional<Path> getLastFolder() {
        return Optional.ofNullable(this.lastFolder);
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
        return this.selected.flatMap(image -> shown(image).flatMap(pixels -> image.pointerProperty()
                .map(pixel -> formatColor(pixels.argb(pixel.x(), pixel.y()))))).orElse("");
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

    /// {@return a note about the files that are still being read as text, empty if there are none}
    public ObservableValue<String> loadingText() {
        return this.loading.map(count -> count.intValue() == 0 ? "" : Messages.format("status.loading", count));
    }

    private static Executor singleThread(final String name) {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name(name).daemon().factory());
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
        return this.selected.flatMap(image -> image.outOfMemoryProperty().flatMap(failed -> failed
                ? new SimpleObjectProperty<>(Messages.format("status.outOfMemory"))
                : image.calculationProperty().map(MainViewModel::formatTime))).orElse("");
    }

    private static String formatTime(final Calculation calculation) {
        return calculation.chain().steps().stream().anyMatch(Step::enabled)
                ? Messages.format("status.time", calculation.time().toMillis()) : "";
    }
}
