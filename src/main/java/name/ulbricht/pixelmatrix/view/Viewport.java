package name.ulbricht.pixelmatrix.view;

import java.util.Optional;

import name.ulbricht.pixelmatrix.engine.ImageSection;

/// The visible part of an image. It converts between positions on the screen and positions in the image.
///
/// Screen positions are measured in physical pixels from the upper left corner of the view, so an image at 100 %
/// is sharp on every screen. The center of the view never leaves the image.
///
/// @param imageWidth  the number of columns of the image
/// @param imageHeight the number of rows of the image
/// @param centerX     the image position in the center of the view, horizontally; limited to the image
/// @param centerY     the image position in the center of the view, vertically; limited to the image
/// @param zoom        the number of screen pixels per image pixel; limited to the allowed range
/// @param width       the width of the view in screen pixels
/// @param height      the height of the view in screen pixels
public record Viewport(int imageWidth, int imageHeight, double centerX, double centerY, double zoom, int width,
                       int height) {

    /// The smallest zoom.
    public static final double MIN_ZOOM = 0.05;

    /// The largest zoom.
    public static final double MAX_ZOOM = 32;

    /// Limits the center and the zoom.
    public Viewport {
        centerX = Math.clamp(centerX, 0.0, imageWidth);
        centerY = Math.clamp(centerY, 0.0, imageHeight);
        zoom = Math.clamp(zoom, MIN_ZOOM, MAX_ZOOM);
    }

    /// {@return a view without size of the center of an image}
    ///
    /// @param imageWidth  the number of columns of the image
    /// @param imageHeight the number of rows of the image
    public static Viewport of(final int imageWidth, final int imageHeight) {
        return new Viewport(imageWidth, imageHeight, imageWidth / 2.0, imageHeight / 2.0, 1, 0, 0);
    }

    /// {@return the view in another size with the same center}
    ///
    /// @param newWidth  the new width in screen pixels
    /// @param newHeight the new height in screen pixels
    public Viewport resized(final int newWidth, final int newHeight) {
        return new Viewport(this.imageWidth, this.imageHeight, this.centerX, this.centerY, this.zoom, newWidth,
                newHeight);
    }

    /// {@return the view after the image was dragged}
    ///
    /// @param deltaX the distance in screen pixels to the right
    /// @param deltaY the distance in screen pixels down
    public Viewport dragged(final double deltaX, final double deltaY) {
        return with(this.centerX - deltaX / this.zoom, this.centerY - deltaY / this.zoom, this.zoom);
    }

    /// {@return the view with another zoom and the same center}
    ///
    /// @param newZoom the new zoom
    public Viewport zoomed(final double newZoom) {
        return with(this.centerX, this.centerY, newZoom);
    }

    /// {@return the view with another zoom; the image position under an anchor stays there if possible}
    ///
    /// @param newZoom the new zoom
    /// @param anchorX the horizontal screen position of the anchor
    /// @param anchorY the vertical screen position of the anchor
    public Viewport zoomed(final double newZoom, final double anchorX, final double anchorY) {
        final var zoomed = zoomed(newZoom);
        return with(this.centerX + toImageX(anchorX) - zoomed.toImageX(anchorX),
                this.centerY + toImageY(anchorY) - zoomed.toImageY(anchorY), newZoom);
    }

    /// {@return a view of the whole image, as large as possible}
    ///
    /// @param maxZoom the zoom that is not exceeded
    public Viewport fitted(final double maxZoom) {
        final var fitting = Math.min((double) this.width / this.imageWidth, (double) this.height / this.imageHeight);
        return with(this.imageWidth / 2.0, this.imageHeight / 2.0, Math.min(fitting, maxZoom));
    }

    /// {@return the pixel at a screen position, or empty outside of the image}
    ///
    /// @param screenX the horizontal screen position
    /// @param screenY the vertical screen position
    public Optional<Pixel> pixelAt(final double screenX, final double screenY) {
        final var x = (int) Math.floor(toImageX(screenX));
        final var y = (int) Math.floor(toImageY(screenY));
        return x >= 0 && x < this.imageWidth && y >= 0 && y < this.imageHeight
                ? Optional.of(new Pixel(x, y)) : Optional.empty();
    }

    /// {@return the horizontal screen position of the left side of a column}
    ///
    /// @param column the column of the image
    public double screenX(final int column) {
        return (column - this.centerX) * this.zoom + this.width / 2.0;
    }

    /// {@return the vertical screen position of the upper side of a row}
    ///
    /// @param row the row of the image
    public double screenY(final int row) {
        return (row - this.centerY) * this.zoom + this.height / 2.0;
    }

    /// {@return the part of the image to draw}
    public ImageSection section() {
        return new ImageSection(toImageX(0), toImageY(0), this.zoom, this.width, this.height);
    }

    private Viewport with(final double newCenterX, final double newCenterY, final double newZoom) {
        return new Viewport(this.imageWidth, this.imageHeight, newCenterX, newCenterY, newZoom, this.width,
                this.height);
    }

    private double toImageX(final double screenX) {
        return this.centerX + (screenX - this.width / 2.0) / this.zoom;
    }

    private double toImageY(final double screenY) {
        return this.centerY + (screenY - this.height / 2.0) / this.zoom;
    }
}
