package name.ulbricht.pixelmatrix.view;

import java.nio.IntBuffer;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Subscription;

import name.ulbricht.pixelmatrix.engine.ImageRenderer;
import name.ulbricht.pixelmatrix.engine.PixelImage;

/// Shows the visible part of an image, lets the user move and zoom it with the mouse and pin a pixel with a click.
///
/// Only as many pixels as the pane has on the screen are handed to JavaFX, whatever the size of the image.
public final class ImagePane extends Region {

    private static final double ZOOM_PER_SCROLL_PIXEL = 1.0025;
    private static final double MIN_PIN_SIZE = 8;

    private final ObjectProperty<ImageViewModel> image = new SimpleObjectProperty<>(this, "image");
    private final ObjectProperty<PixelImage> picture = new SimpleObjectProperty<>(this, "picture");
    private final BooleanProperty gridVisible = new SimpleBooleanProperty(this, "gridVisible");
    private final ImageView screen = new ImageView();
    /// Marks the pinned pixel.
    private final Rectangle pin = new Rectangle();
    private PixelBuffer<IntBuffer> pixels;
    private Subscription viewportSubscription = Subscription.EMPTY;
    /// The last position of the pointer while the image is moved, or `null`.
    private Point2D dragPosition;

    /// Creates a pane without image.
    public ImagePane() {
        getStyleClass().add("image-pane");
        this.screen.setManaged(false);
        this.screen.setMouseTransparent(true);
        this.screen.setSmooth(false);
        this.pin.getStyleClass().add("pin");
        this.pin.setManaged(false);
        this.pin.setMouseTransparent(true);
        getChildren().addAll(this.screen, this.pin);
        // only the visible part of the marker, not over the neighbors of the pane
        final var clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        setFocusTraversable(true);

        this.image.subscribe(this::changeImage);
        this.image.flatMap(ImageViewModel::pinnedProperty).subscribe(_ -> requestLayout());
        this.picture.subscribe(_ -> requestLayout());
        this.gridVisible.subscribe(this::requestLayout);
        // the window may move to a screen with another scale
        sceneProperty().flatMap(scene -> scene.windowProperty()).flatMap(window -> window.renderScaleXProperty())
                .subscribe(_ -> requestLayout());

        setOnMouseMoved(this::movePointer);
        setOnMouseExited(_ -> removePointer());
        setOnMousePressed(this::handleMousePressed);
        setOnMouseDragged(this::handleMouseDragged);
        setOnMouseReleased(_ -> endDrag());
        setOnMouseClicked(this::handleMouseClicked);
        setOnScroll(this::handleScroll);
    }

    /// {@return the image to move, zoom and point at, or `null`}
    public ObjectProperty<ImageViewModel> imageProperty() {
        return this.image;
    }

    /// {@return the pixels to show: the result or the original of the image; not `null` with an image}
    public ObjectProperty<PixelImage> pictureProperty() {
        return this.picture;
    }

    /// {@return whether lines separate the pixels at a large zoom}
    public BooleanProperty gridVisibleProperty() {
        return this.gridVisible;
    }

    private void changeImage(final ImageViewModel oldImage, final ImageViewModel newImage) {
        if (oldImage != null) {
            // it does not notice when the pointer leaves the pane
            oldImage.removePointer();
        }
        this.viewportSubscription.unsubscribe();
        endDrag();
        // a layout is done at most once per frame, however many changes there are
        this.viewportSubscription = newImage == null ? Subscription.EMPTY
                : newImage.viewportProperty().subscribe(this::requestLayout);
        requestLayout();
    }

    @Override
    protected void layoutChildren() {
        final var scale = scale();
        final var width = (int) Math.round(getWidth() * scale);
        final var height = (int) Math.round(getHeight() * scale);
        final var shown = this.image.get();
        this.screen.setVisible(shown != null && width > 0 && height > 0);
        if (!this.screen.isVisible()) {
            this.pin.setVisible(false);
            return;
        }
        if (shown.getViewport().width() != width || shown.getViewport().height() != height) {
            shown.resizeView(width, height);
        }
        if (this.pixels == null || this.pixels.getWidth() != width || this.pixels.getHeight() != height) {
            this.pixels = new PixelBuffer<>(width, height, IntBuffer.allocate(width * height),
                    PixelFormat.getIntArgbPreInstance());
            this.screen.setImage(new WritableImage(this.pixels));
        }
        this.screen.setFitWidth(width / scale);
        this.screen.setFitHeight(height / scale);
        this.pixels.updateBuffer(buffer -> {
            ImageRenderer.render(this.picture.get(), shown.getViewport().section(), this.gridVisible.get(),
                    buffer.getBuffer().array());
            return null;
        });
        layoutPin(shown.getViewport(), shown.pinnedProperty().get(), scale);
    }

    private void layoutPin(final Viewport viewport, final Pixel pixel, final double scale) {
        this.pin.setVisible(pixel != null);
        if (pixel != null) {
            // at a small zoom, the frame stays large enough to be seen
            final var size = Math.max(viewport.zoom(), MIN_PIN_SIZE);
            this.pin.setX((viewport.screenX(pixel.x()) + (viewport.zoom() - size) / 2) / scale);
            this.pin.setY((viewport.screenY(pixel.y()) + (viewport.zoom() - size) / 2) / scale);
            this.pin.setWidth(size / scale);
            this.pin.setHeight(size / scale);
        }
    }

    /// The number of physical pixels per JavaFX pixel.
    private double scale() {
        final var window = getScene() == null ? null : getScene().getWindow();
        return window == null ? 1 : window.getRenderScaleX();
    }

    private void movePointer(final MouseEvent event) {
        if (this.image.get() != null) {
            this.image.get().movePointer(event.getX() * scale(), event.getY() * scale());
        }
    }

    private void removePointer() {
        if (this.image.get() != null) {
            this.image.get().removePointer();
        }
    }

    private void handleMousePressed(final MouseEvent event) {
        requestFocus();
        if (event.getButton() == MouseButton.PRIMARY || event.getButton() == MouseButton.MIDDLE) {
            this.dragPosition = new Point2D(event.getX(), event.getY());
        }
    }

    private void handleMouseDragged(final MouseEvent event) {
        if (this.dragPosition != null && this.image.get() != null) {
            setCursor(Cursor.CLOSED_HAND);
            final var position = new Point2D(event.getX(), event.getY());
            final var distance = position.subtract(this.dragPosition).multiply(scale());
            this.dragPosition = position;
            this.image.get().drag(distance.getX(), distance.getY());
            movePointer(event);
        }
    }

    private void handleMouseClicked(final MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.isStillSincePress() && this.image.get() != null) {
            // the pane itself may have moved under the pointer
            movePointer(event);
            this.image.get().togglePin();
        }
    }

    private void endDrag() {
        this.dragPosition = null;
        setCursor(null);
    }

    private void handleScroll(final ScrollEvent event) {
        // 0 for horizontal scrolling
        if (this.image.get() != null && event.getDeltaY() != 0) {
            this.image.get().zoomBy(Math.pow(ZOOM_PER_SCROLL_PIXEL, event.getDeltaY()), event.getX() * scale(),
                    event.getY() * scale());
        }
        event.consume();
    }
}
