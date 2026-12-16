package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Point2D;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFormat;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The view model of an opened image: its chain of steps with the result, its visible part and the pixel under the
/// pointer.
public final class ImageViewModel {

    /// The limit of the zoom that stands for a view that is not fitted.
    private static final double NOT_FITTED = 0;

    private final String name;
    private final Path file;
    private final PixelImage original;
    private final ObjectProperty<SaveTarget> saveTarget = new SimpleObjectProperty<>(this, "saveTarget");
    private final ObjectProperty<Chain> savedChain = new SimpleObjectProperty<>(this, "savedChain", Chain.EMPTY);
    private final ReadOnlyBooleanWrapper modified = new ReadOnlyBooleanWrapper(this, "modified");
    private final ReadOnlyObjectWrapper<Viewport> viewport;
    private final ReadOnlyObjectWrapper<Pixel> pointer = new ReadOnlyObjectWrapper<>(this, "pointer");
    /// The position of the pointer in the view, or `null`.
    private Point2D pointerPosition;
    /// While the view is fitted, it follows the size of the window up to this zoom. New images are not enlarged.
    private double fitLimit = 1;

    private final Calculator calculator;
    private final ChainHistory history = new ChainHistory(System::nanoTime);
    private final ReadOnlyObjectWrapper<Calculation> calculation = new ReadOnlyObjectWrapper<>(this, "calculation");
    private final ReadOnlyObjectWrapper<PixelImage> output;
    private final ReadOnlyBooleanWrapper outOfMemory = new ReadOnlyBooleanWrapper(this, "outOfMemory");
    private final ReadOnlyObjectWrapper<Pixel> pinned = new ReadOnlyObjectWrapper<>(this, "pinned");
    private final ReadOnlyObjectWrapper<Pixel> lensPixel = new ReadOnlyObjectWrapper<>(this, "lensPixel");
    private boolean calculating;
    private boolean outdated;

    /// Creates a view model without steps, whose view will be fitted to its size.
    ///
    /// @param name       the name shown to the user until the result is saved
    /// @param file       the file the image was read from, or `null`
    /// @param image      the image as it was read
    /// @param calculator applies the chain
    ImageViewModel(final String name, final Path file, final PixelImage image, final Calculator calculator) {
        this.name = Objects.requireNonNull(name);
        this.file = file;
        this.original = Objects.requireNonNull(image);
        this.calculator = calculator;
        this.output = new ReadOnlyObjectWrapper<>(this, "output", image);
        this.viewport = new ReadOnlyObjectWrapper<>(this, "viewport", Viewport.of(image.width(), image.height()));
        this.modified.bind(Bindings.createBooleanBinding(
                () -> !this.history.stateProperty().get().chain().equals(this.savedChain.get()),
                this.history.stateProperty(), this.savedChain));
        // another pixel may be under the pointer, although it has not moved
        this.viewport.subscribe(_ -> updatePointer());
        this.history.stateProperty().subscribe(this::calculate);
    }

    /// {@return the file the image was read from; empty for samples and images from the clipboard}
    public Optional<Path> getFile() {
        return Optional.ofNullable(this.file);
    }

    /// {@return the name shown to the user: that of the saved file, or else of the opened one}
    public String getName() {
        return getSaveTarget().map(target -> target.file().getFileName().toString()).orElse(this.name);
    }

    /// {@return the name with a mark for unsaved changes}
    public ObservableValue<String> titleText() {
        return Bindings.createStringBinding(
                () -> Messages.format(this.modified.get() ? "image.modified" : "image.unmodified", getName()),
                this.modified, this.saveTarget);
    }

    /// {@return the path of the saved or opened file as text}
    public ObservableValue<String> locationText() {
        return this.saveTarget.map(SaveTarget::file).orElse(this.file)
                .map(Path::toString).orElse(Messages.format("image.noFile"));
    }

    /// {@return a file name for the first save, different from that of the opened file}
    public String getSuggestedFileName() {
        final var extension = this.name.lastIndexOf('.');
        final var base = this.file == null || extension <= 0 ? this.name : this.name.substring(0, extension);
        return Messages.format("save.fileName", base) + "." + getSuggestedFormat().extensions().getFirst();
    }

    /// {@return the format of the saved or opened file if it can be written, or else PNG}
    public ImageFormat getSuggestedFormat() {
        return getSaveTarget().map(SaveTarget::format)
                .or(() -> getFile().flatMap(ImageFormat::of)).orElse(ImageFormat.PNG);
    }

    /// {@return where the result was saved last, or empty}
    public Optional<SaveTarget> getSaveTarget() {
        return Optional.ofNullable(this.saveTarget.get());
    }

    /// {@return whether the chain has changed since the image was opened or saved}
    public ReadOnlyBooleanProperty modifiedProperty() {
        return this.modified.getReadOnlyProperty();
    }

    /// Remembers that the result has been saved.
    ///
    /// @param target where it was saved
    /// @param saved  the chain of the saved result; the current one may be newer
    void markSaved(final SaveTarget target, final Chain saved) {
        this.savedChain.set(saved);
        this.saveTarget.set(target);
    }

    /// {@return the image as it was read}
    public PixelImage getOriginal() {
        return this.original;
    }

    /// {@return the visible part of the image}
    public ReadOnlyObjectProperty<Viewport> viewportProperty() {
        return this.viewport.getReadOnlyProperty();
    }

    /// {@return the visible part of the image}
    public Viewport getViewport() {
        return this.viewport.get();
    }

    /// {@return the pixel under the pointer, or `null`}
    public ReadOnlyObjectProperty<Pixel> pointerProperty() {
        return this.pointer.getReadOnlyProperty();
    }

    /// Changes the size of the view.
    ///
    /// @param width  the width in screen pixels
    /// @param height the height in screen pixels
    public void resizeView(final int width, final int height) {
        final var resized = getViewport().resized(width, height);
        this.viewport.set(this.fitLimit == NOT_FITTED ? resized : resized.fitted(this.fitLimit));
    }

    /// Moves the image.
    ///
    /// @param deltaX the distance in screen pixels to the right
    /// @param deltaY the distance in screen pixels down
    public void drag(final double deltaX, final double deltaY) {
        this.fitLimit = NOT_FITTED;
        this.viewport.set(getViewport().dragged(deltaX, deltaY));
    }

    /// Changes the zoom towards the center of the view.
    ///
    /// @param zoom the new zoom
    public void zoomTo(final double zoom) {
        this.fitLimit = NOT_FITTED;
        this.viewport.set(getViewport().zoomed(zoom));
    }

    /// Changes the zoom towards a position.
    ///
    /// @param factor  the factor for the current zoom
    /// @param screenX the horizontal screen position
    /// @param screenY the vertical screen position
    public void zoomBy(final double factor, final double screenX, final double screenY) {
        this.fitLimit = NOT_FITTED;
        this.viewport.set(getViewport().zoomed(getViewport().zoom() * factor, screenX, screenY));
    }

    /// Shows the whole image as large as possible, also after changes of the size of the view.
    public void fit() {
        this.fitLimit = Viewport.MAX_ZOOM;
        this.viewport.set(getViewport().fitted(this.fitLimit));
    }

    /// Moves the pointer to a position in the view. The lens follows it unless it is pinned.
    ///
    /// @param screenX the horizontal screen position
    /// @param screenY the vertical screen position
    public void movePointer(final double screenX, final double screenY) {
        this.pointerPosition = new Point2D(screenX, screenY);
        updatePointer();
    }

    /// Removes the pointer from the view.
    public void removePointer() {
        this.pointerPosition = null;
        updatePointer();
    }

    private void updatePointer() {
        final var position = this.pointerPosition;
        final var pixel = position == null ? null
                : getViewport().pixelAt(position.getX(), position.getY()).orElse(null);
        this.pointer.set(pixel);
        if (this.pinned.get() == null) {
            this.lensPixel.set(pixel);
        }
    }

    /// {@return the pixel whose calculation is explained, or `null`}
    public ReadOnlyObjectProperty<Pixel> lensPixelProperty() {
        return this.lensPixel.getReadOnlyProperty();
    }

    /// {@return the pixel the lens stays at, or `null` if it follows the pointer}
    public ReadOnlyObjectProperty<Pixel> pinnedProperty() {
        return this.pinned.getReadOnlyProperty();
    }

    /// Pins the lens to the pixel under the pointer. If it is pinned there already or there is none, it is released.
    public void togglePin() {
        final var pixel = this.pointer.get();
        if (pixel == null || pixel.equals(this.pinned.get())) {
            releasePin();
        } else {
            this.lensPixel.set(pixel);
            this.pinned.set(pixel);
        }
    }

    /// Lets the lens follow the pointer again.
    public void releasePin() {
        this.pinned.set(null);
        this.lensPixel.set(this.pointer.get());
    }

    /// {@return the chain and its selected step}
    public ReadOnlyObjectProperty<ChainState> chainProperty() {
        return this.history.stateProperty();
    }

    /// {@return the chain and its selected step}
    public ChainState getChain() {
        return chainProperty().get();
    }

    /// Changes the chain.
    ///
    /// @param changed the new chain and selection
    public void changeChain(final ChainState changed) {
        this.history.change(changed, null);
    }

    /// Replaces the selected step.
    ///
    /// @param step  the new step
    /// @param value identifies the changed value; quick changes of the same one are undone together
    public void changeSelectedStep(final Step step, final Object value) {
        final var selected = getChain().selected();
        this.history.change(new ChainState(getChain().chain().with(selected, step), selected), value);
    }

    /// Selects a step of the chain.
    ///
    /// @param index the position of the step
    public void selectStep(final int index) {
        this.history.select(index);
    }

    /// {@return whether a change of the chain can be undone}
    public ReadOnlyBooleanProperty undoableProperty() {
        return this.history.undoableProperty();
    }

    /// {@return whether an undone change can be repeated}
    public ReadOnlyBooleanProperty redoableProperty() {
        return this.history.redoableProperty();
    }

    /// Takes back the last change of the chain, if there is one.
    public void undo() {
        this.history.undo();
    }

    /// Repeats the change of the chain that was undone last, if there is one.
    public void redo() {
        this.history.redo();
    }

    /// {@return the last finished calculation, which may be behind the chain; `null` before the first one}
    public ReadOnlyObjectProperty<Calculation> calculationProperty() {
        return this.calculation.getReadOnlyProperty();
    }

    /// {@return the result of the last finished calculation}
    public ReadOnlyObjectProperty<PixelImage> outputProperty() {
        return this.output.getReadOnlyProperty();
    }

    /// {@return whether the last calculation failed because of missing memory}
    public ReadOnlyBooleanProperty outOfMemoryProperty() {
        return this.outOfMemory.getReadOnlyProperty();
    }

    /// Applies the chain in the background.
    ///
    /// A running calculation is finished first, so the image keeps changing while a value is being dragged. After
    /// that, only the newest state is calculated.
    void calculate() {
        if (this.calculating) {
            this.outdated = true;
            return;
        }
        this.calculating = true;
        this.outdated = false;
        this.calculator.calculate(this.original, getChain(), this.calculation.get(), this::show);
    }

    /// Takes over a finished calculation.
    ///
    /// @param result the calculation, or `null` if there was not enough memory
    void show(final Calculation result) {
        this.calculating = false;
        this.outOfMemory.set(result == null);
        if (result != null) {
            this.calculation.set(result);
            this.output.set(result.output());
        }
        if (this.outdated) {
            calculate();
        }
    }
}
