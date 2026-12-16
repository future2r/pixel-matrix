package name.ulbricht.pixelmatrix.image;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;

import name.ulbricht.pixelmatrix.engine.PixelImage;

/// Reads image files in all formats of the JDK.
public final class ImageFiles {

    private ImageFiles() {
    }

    /// {@return the file name extensions of all readable formats, in lower case and alphabetical order}
    public static List<String> readableExtensions() {
        return Arrays.stream(ImageIO.getReaderFileSuffixes())
                .filter(extension -> !extension.isBlank())
                .map(extension -> extension.toLowerCase(Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
    }

    /// Reads an image. Of a file with several images, this is the first one.
    ///
    /// @param file the file
    /// @return the image in the sRGB color space with 8 bits per channel
    /// @throws UnsupportedImageException if the content has no known format
    /// @throws IOException               if the file cannot be read or is damaged
    public static PixelImage read(final Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            final var image = ImageIO.read(input);
            if (image == null) {
                throw new UnsupportedImageException(file);
            }
            return convert(image);
        } catch (final RuntimeException e) {
            // the readers of the JDK do not always report damaged files as an IOException
            throw new IOException("Damaged image: " + e.getMessage(), e);
        }
    }

    static PixelImage convert(final BufferedImage image) {
        final var colors = image.getColorModel().getColorSpace();
        if (colors.getType() == ColorSpace.TYPE_GRAY && image.getColorModel().getComponentSize(0) <= 16) {
            return convertGray(image);
        }
        if (colors.isCS_sRGB()) {
            return copy(image);
        }
        // BufferedImage.getRGB converts other color spaces pixel by pixel, which takes far too long
        final var converted = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        new ColorConvertOp(null).filter(image, converted);
        return copy(converted);
    }

    private static PixelImage copy(final BufferedImage image) {
        final var width = image.getWidth();
        final var height = image.getHeight();
        return PixelImage.create(width, height, pixels -> image.getRGB(0, 0, width, height, pixels, 0, width));
    }

    /// Takes the gray values as they are stored. The color model of the JDK treats them as linear light and would
    /// make the image brighter.
    private static PixelImage convertGray(final BufferedImage image) {
        final var width = image.getWidth();
        final var raster = image.getRaster();
        final var model = image.getColorModel();
        final var bands = raster.getNumBands();
        final var maximum = (1 << model.getComponentSize(0)) - 1;
        final var alphaMaximum = model.hasAlpha() ? (1 << model.getComponentSize(1)) - 1 : 0;
        return PixelImage.create(width, image.getHeight(), pixels -> {
            final var samples = new int[bands * width];
            for (var y = 0; y < image.getHeight(); y++) {
                raster.getPixels(0, y, width, 1, samples);
                for (var x = 0; x < width; x++) {
                    final var gray = scale(samples[bands * x], maximum);
                    final var alpha = alphaMaximum == 0 ? 0xFF : scale(samples[bands * x + 1], alphaMaximum);
                    pixels[y * width + x] = alpha << 24 | gray * 0x010101;
                }
            }
        });
    }

    private static int scale(final int value, final int maximum) {
        return (value * 255 + maximum / 2) / maximum;
    }
}
