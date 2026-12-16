package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;
import java.util.Objects;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The view model of an opened image: its chain of steps with the result, its visible part and the pixel under the
/// pointer.
public final class ImageViewModel {

    /// The limit of the zoom that stands for a view that is not fitted.
    private static final double NOT_FITTED = 0;

    private final Path file;
    private final PixelImage original;
    private final ReadOnlyObjectWrapper<Viewport> viewport;
    private final ReadOnlyObjectWrapper<Pixel> pointer = new ReadOnlyObjectWrapper<>(this, "pointer");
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
    /// @param file  the file the image was read from
    /// @param image the image as it was read
    /// @param calculator applies the chain
    ImageViewModel(final Path file, final PixelImage image, final Calculator calculator) {
        this.file = Objects.requireNonNull(file);
        this.original = Objects.requireNonNull(image);
        this.calculator = calculator;
        this.output = new ReadOnlyObjectWrapper<>(this, "output", image);
        this.viewport = new ReadOnlyObjectWrapper<>(this, "viewport", Viewport.of(image.width(), image.height()));
        this.history.stateProperty().subscribe(this::calculate);
    }

    /// {@return the file the image was read from}
    public Path getFile() {
        return this.file;
    }

    /// {@return the name shown to the user}
    public String getName() {
        return this.file.getFileName().toString();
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
        point(getViewport().pixelAt(screenX, screenY).orElse(null));
    }

    /// Removes the pointer from the view.
    public void removePointer() {
        point(null);
    }

    private void point(final Pixel pixel) {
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

    private void show(final Calculation result) {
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
