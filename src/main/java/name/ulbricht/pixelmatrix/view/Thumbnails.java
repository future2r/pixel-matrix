package name.ulbricht.pixelmatrix.view;

import java.util.List;

import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.ImageRenderer;
import name.ulbricht.pixelmatrix.engine.ImageSection;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Entry;

/// Calculates the thumbnails of the presets in the background: a small copy of an image with the effect of each preset.
final class Thumbnails {

    /// The largest size of a thumbnail in pixels; `PresetCell.fxml` shows it at half the size, so that it is sharp on
    /// scaled screens, too.
    static final int SIZE = 128;

    private final Threads threads;
    /// The newest image or sample, also read by the thread that calculates.
    private volatile Object source;
    /// The source of the small image, which is only used by that thread.
    private Object reducedSource;
    private PixelImage reduced;

    /// Creates a calculation without an image.
    ///
    /// @param threads where the work is done
    Thumbnails(final Threads threads) {
        this.threads = threads;
    }

    /// Changes the image of the following calculations.
    ///
    /// @param image the image, or `null` for a sample
    /// @return whether it is another one than before
    boolean changeImage(final PixelImage image) {
        final Object newSource = image == null ? SampleImage.LANDSCAPE : image;
        if (newSource == this.source) {
            return false;
        }
        this.source = newSource;
        this.threads.library().execute(() -> reduce(newSource));
        return true;
    }

    private void reduce(final Object newSource) {
        // a newer image makes this work useless
        if (newSource == this.source) {
            this.reduced = reduced(newSource instanceof final PixelImage image ? image
                    : SampleImage.LANDSCAPE.create());
            this.reducedSource = newSource;
        }
    }

    private static PixelImage reduced(final PixelImage image) {
        final var zoom = Math.min(1, (double) SIZE / Math.max(image.width(), image.height()));
        return zoom == 1 ? image : ImageRenderer.shrink(image, zoom, Math.max(1, (int) (zoom * image.width())),
                Math.max(1, (int) (zoom * image.height())));
    }

    /// Gives presets their thumbnails.
    void calculate(final List<Entry> entries) {
        this.threads.library().execute(() -> calculateNow(entries));
    }

    private void calculateNow(final List<Entry> entries) {
        final var currentSource = this.source;
        if (this.reducedSource != currentSource) {
            // another calculation follows for the newer image
            return;
        }
        final var engine = EngineType.JAVA.create();
        final var pictures = entries.stream()
                .map(entry -> onChecker(engine.apply(entry.preset().chain(), this.reduced))).toList();
        this.threads.userInterface().execute(() -> {
            if (currentSource == this.source) {
                for (var i = 0; i < pictures.size(); i++) {
                    entries.get(i).setThumbnail(pictures.get(i));
                }
            }
        });
    }

    private static PixelImage onChecker(final PixelImage image) {
        return PixelImage.create(image.width(), image.height(), pixels -> ImageRenderer.render(image,
                new ImageSection(0, 0, 1, image.width(), image.height()), false, pixels));
    }
}
