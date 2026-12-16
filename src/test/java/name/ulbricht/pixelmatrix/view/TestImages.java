package name.ulbricht.pixelmatrix.view;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/// Image files for the tests.
final class TestImages {

    private TestImages() {
    }

    /// Writes a landscape of colors: red grows to the right, green grows downwards, with blue circles.
    static Path write(final Path folder, final String name, final int width, final int height) throws IOException {
        final var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (var y = 0; y < height; y++) {
            for (var x = 0; x < width; x++) {
                final var blue = (int) (127 + 127 * Math.sin(Math.hypot(x - width / 2.0, y - height / 2.0) / 12));
                image.setRGB(x, y, 255 * x / width << 16 | 255 * y / height << 8 | blue);
            }
        }
        final var file = folder.resolve(name);
        ImageIO.write(image, "png", file.toFile());
        return file;
    }
}
