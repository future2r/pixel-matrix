package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;
import java.util.Objects;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

import name.ulbricht.pixelmatrix.engine.PixelImage;

/// The view model of an opened image: the image itself, its visible part and the pixel under the pointer.
public final class ImageViewModel {

    /// The limit of the zoom that stands for a view that is not fitted.
    private static final double NOT_FITTED = 0;

    private final Path file;
    private final PixelImage image;
    private final ReadOnlyObjectWrapper<Viewport> viewport;
    private final ReadOnlyObjectWrapper<Pixel> pointer = new ReadOnlyObjectWrapper<>(this, "pointer");
    /// While the view is fitted, it follows the size of the window up to this zoom. New images are not enlarged.
    private double fitLimit = 1;

    /// Creates a view model whose view will be fitted to its size.
    ///
    /// @param file  the file the image was read from
    /// @param image the image
    public ImageViewModel(final Path file, final PixelImage image) {
        this.file = Objects.requireNonNull(file);
        this.image = Objects.requireNonNull(image);
        this.viewport = new ReadOnlyObjectWrapper<>(this, "viewport", Viewport.of(image.width(), image.height()));
    }

    /// {@return the file the image was read from}
    public Path getFile() {
        return this.file;
    }

    /// {@return the name shown to the user}
    public String getName() {
        return this.file.getFileName().toString();
    }

    /// {@return the image}
    public PixelImage getImage() {
        return this.image;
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

    /// Moves the pointer to a position in the view.
    ///
    /// @param screenX the horizontal screen position
    /// @param screenY the vertical screen position
    public void movePointer(final double screenX, final double screenY) {
        this.pointer.set(getViewport().pixelAt(screenX, screenY).orElse(null));
    }

    /// Removes the pointer from the view.
    public void removePointer() {
        this.pointer.set(null);
    }
}
