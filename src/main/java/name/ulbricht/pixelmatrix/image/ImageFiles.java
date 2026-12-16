package name.ulbricht.pixelmatrix.image;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.util.AtomicFile;

/// Reads and writes image files in the formats of the JDK.
public final class ImageFiles {

    private static final int MAX_GIF_SIZE = 0xFFFF;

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
        if (Files.isDirectory(file)) {
            // Windows would report a missing permission
            throw new IOException(Messages.format("image.error.folder"));
        }
        try (var input = Files.newInputStream(file)) {
            final var image = ImageIO.read(input);
            if (image != null) {
                return convert(image);
            }
            if (ImageFormat.of(file).equals(Optional.of(ImageFormat.WBMP))) {
                return convert(readWbmp(file));
            }
            throw new UnsupportedImageException(file);
        } catch (final RuntimeException e) {
            // the readers of the JDK do not always report damaged files as an IOException
            throw new IOException(Messages.format("image.error.damaged", Messages.describe(e)), e);
        }
    }

    /// Reads a file as WBMP. The JDK does not recognize this format if the image is large.
    private static BufferedImage readWbmp(final Path file) throws IOException {
        final var reader = ImageIO.getImageReadersByFormatName(ImageFormat.WBMP.name()).next();
        try (var input = Files.newInputStream(file); var stream = ImageIO.createImageInputStream(input)) {
            reader.setInput(stream);
            return reader.read(0);
        } finally {
            reader.dispose();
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

    /// Writes an image. Formats without transparency get it on white.
    ///
    /// @param image   the image
    /// @param file    the file to create or replace; it stays unchanged if writing fails
    /// @param format  the format
    /// @param quality the quality from 0 to 1; only for JPEG
    /// @throws IOException if the file cannot be written
    public static void write(final PixelImage image, final Path file, final ImageFormat format, final double quality)
            throws IOException {
        if (format == ImageFormat.GIF && Math.max(image.width(), image.height()) > MAX_GIF_SIZE) {
            // the JDK would write a damaged file
            throw new IOException(Messages.format("image.error.gifSize", MAX_GIF_SIZE));
        }
        final var content = switch (format) {
            case PNG, TIFF, GIF -> toBufferedImage(image, hasTransparency(image));
            case JPEG, BMP -> toBufferedImage(image, false);
            case WBMP -> toBlackAndWhite(image);
        };
        AtomicFile.write(file, output -> write(content, output, format, quality));
    }

    private static void write(final BufferedImage image, final OutputStream output, final ImageFormat format,
            final double quality) throws IOException {
        final var writer = ImageIO.getImageWritersByFormatName(format.name()).next();
        try (var stream = ImageIO.createImageOutputStream(output)) {
            final var parameters = writer.getDefaultWriteParam();
            if (format == ImageFormat.JPEG) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality((float) quality);
            } else if (format == ImageFormat.GIF) {
                // the JDK misplaces rows when it reads small interlaced images (JDK-8395707)
                parameters.setProgressiveMode(ImageWriteParam.MODE_DISABLED);
            } else if (format == ImageFormat.TIFF) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionType("LZW");
            }
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), parameters);
        } catch (final RuntimeException e) {
            // like the readers
            throw new IOException(Messages.describe(e), e);
        } finally {
            writer.dispose();
        }
    }

    /// {@return whether an image has pixels that are not completely opaque}
    static boolean hasTransparency(final PixelImage image) {
        for (var y = 0; y < image.height(); y++) {
            for (var x = 0; x < image.width(); x++) {
                if (image.argb(x, y) >>> 24 != 0xFF) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BufferedImage toBufferedImage(final PixelImage image, final boolean transparent) {
        final var target = new BufferedImage(image.width(), image.height(),
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        final var row = new int[image.width()];
        for (var y = 0; y < image.height(); y++) {
            for (var x = 0; x < image.width(); x++) {
                row[x] = transparent ? image.argb(x, y) : onWhite(image.argb(x, y));
            }
            target.setRGB(0, y, image.width(), 1, row, 0, image.width());
        }
        return target;
    }

    private static BufferedImage toBlackAndWhite(final PixelImage image) {
        final var target = new BufferedImage(image.width(), image.height(), BufferedImage.TYPE_BYTE_BINARY);
        for (var y = 0; y < image.height(); y++) {
            for (var x = 0; x < image.width(); x++) {
                final var color = onWhite(image.argb(x, y));
                final var brightness = 299 * (color >> 16 & 0xFF) + 587 * (color >> 8 & 0xFF) + 114 * (color & 0xFF);
                target.getRaster().setSample(x, y, 0, brightness < 127_500 ? 0 : 1);
            }
        }
        return target;
    }

    private static int onWhite(final int argb) {
        final var alpha = argb >>> 24;
        return alpha == 0xFF ? argb : 0xFF000000 | onWhite(argb >> 16 & 0xFF, alpha) << 16
                | onWhite(argb >> 8 & 0xFF, alpha) << 8 | onWhite(argb & 0xFF, alpha);
    }

    private static int onWhite(final int value, final int alpha) {
        return (value * alpha + 255 * (255 - alpha) + 127) / 255;
    }
}
