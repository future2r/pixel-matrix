package name.ulbricht.pixelmatrix.view;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;

import name.ulbricht.pixelmatrix.engine.PixelImage;

/// Converts images from and to those of JavaFX.
final class ImageExchange {

    private ImageExchange() {
    }

    static PixelImage fromFx(final Image image) {
        final var width = (int) image.getWidth();
        final var height = (int) image.getHeight();
        return PixelImage.create(width, height, pixels -> image.getPixelReader()
                .getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width));
    }

    static Image toFx(final PixelImage image) {
        final var width = image.width();
        final var target = new WritableImage(width, image.height());
        final var row = new int[width];
        for (var y = 0; y < image.height(); y++) {
            for (var x = 0; x < width; x++) {
                row[x] = image.argb(x, y);
            }
            target.getPixelWriter().setPixels(0, y, width, 1, PixelFormat.getIntArgbInstance(), row, 0, width);
        }
        return target;
    }
}
