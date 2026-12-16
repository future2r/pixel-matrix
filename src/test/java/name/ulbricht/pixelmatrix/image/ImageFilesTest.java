package name.ulbricht.pixelmatrix.image;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import name.ulbricht.pixelmatrix.engine.PixelImage;

class ImageFilesTest {

    @TempDir
    private Path folder;

    @ParameterizedTest
    @ValueSource(strings = {"png", "bmp", "gif", "tiff"})
    void losslessFormats(final String format) throws IOException {
        // not smaller: the JDK misplaces rows of interlaced GIF images with a height of 2 to 4 (JDK-8395707)
        final var image = new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xFF0000);
        image.setRGB(29, 0, 0x00FF00);
        image.setRGB(10, 19, 0x0000FF);
        final var read = ImageFiles.read(write(image, format));
        assertEquals(30, read.width());
        assertEquals(20, read.height());
        assertEquals(0xFFFF0000, read.argb(0, 0));
        assertEquals(0xFF00FF00, read.argb(29, 0));
        assertEquals(0xFF0000FF, read.argb(10, 19));
        assertEquals(0xFF000000, read.argb(0, 10));
    }

    @Test
    void jpeg() throws IOException {
        final var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        fill(image, 0x808080);
        assertEquals(0xFF808080, ImageFiles.read(write(image, "jpg")).argb(8, 8));
    }

    @Test
    void blackAndWhite() throws IOException {
        final var image = new BufferedImage(9, 1, BufferedImage.TYPE_BYTE_BINARY);
        image.setRGB(8, 0, 0xFFFFFF);
        final var read = ImageFiles.read(write(image, "wbmp"));
        assertEquals(0xFF000000, read.argb(0, 0));
        assertEquals(0xFFFFFFFF, read.argb(8, 0));
    }

    @Test
    void transparencyIsKept() throws IOException {
        final var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x40102030);
        assertEquals(0x40102030, ImageFiles.read(write(image, "png")).argb(0, 0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"png", "jpg", "tiff"})
    void grayValuesAreNotChanged(final String format) throws IOException {
        final var image = new BufferedImage(16, 16, BufferedImage.TYPE_BYTE_GRAY);
        final var samples = new int[16 * 16];
        Arrays.fill(samples, 128);
        image.getRaster().setSamples(0, 0, 16, 16, 0, samples);
        assertEquals(0xFF808080, ImageFiles.read(write(image, format)).argb(8, 8));
    }

    @Test
    void sixteenBitGrayIsReduced() throws IOException {
        final var image = new BufferedImage(2, 1, BufferedImage.TYPE_USHORT_GRAY);
        image.getRaster().setSample(0, 0, 0, 65_535);
        image.getRaster().setSample(1, 0, 0, 0x8080);
        final var read = ImageFiles.read(write(image, "png"));
        assertEquals(0xFFFFFFFF, read.argb(0, 0));
        assertEquals(0xFF808080, read.argb(1, 0));
    }

    @Test
    void grayImagesKeepTheirTransparency() {
        final var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY), true, false,
                ComponentColorModel.TRANSLUCENT, DataBuffer.TYPE_BYTE);
        final var image = new BufferedImage(model, model.createCompatibleWritableRaster(2, 1), false, null);
        image.getRaster().setPixel(0, 0, new int[] {128, 64});
        image.getRaster().setPixel(1, 0, new int[] {255, 255});
        final var converted = ImageFiles.convert(image);
        assertEquals(0x40808080, converted.argb(0, 0));
        assertEquals(0xFFFFFFFF, converted.argb(1, 0));
    }

    @Test
    void otherColorSpacesAreConverted() {
        final var model = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_LINEAR_RGB), false, false,
                ComponentColorModel.OPAQUE, DataBuffer.TYPE_BYTE);
        final var image = new BufferedImage(model, model.createCompatibleWritableRaster(1, 1), false, null);
        image.getRaster().setPixel(0, 0, new int[] {55, 55, 55});
        final var red = ImageFiles.convert(image).argb(0, 0) >> 16 & 0xFF;
        // linear 55 is sRGB 128
        assertEquals(128, red, 1);
    }

    @Test
    void unknownFormat() throws IOException {
        final var file = Files.writeString(this.folder.resolve("text.png"), "not an image");
        assertThrows(UnsupportedImageException.class, () -> ImageFiles.read(file));
    }

    @Test
    void damagedAndMissingFiles() throws IOException {
        final var file = write(new BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB), "png");
        Files.write(file, Arrays.copyOf(Files.readAllBytes(file), 60));
        assertThrows(IOException.class, () -> ImageFiles.read(file));
        assertThrows(NoSuchFileException.class, () -> ImageFiles.read(this.folder.resolve("missing.png")));
        assertEquals("this is a folder",
                assertThrows(IOException.class, () -> ImageFiles.read(this.folder)).getMessage());
    }

    @Test
    void extensions() {
        assertTrue(ImageFiles.readableExtensions()
                .containsAll(List.of("bmp", "gif", "jpeg", "jpg", "png", "tif", "tiff", "wbmp")));
    }

    @ParameterizedTest
    @EnumSource(ImageFormat.class)
    void everyFormatCanBeWritten(final ImageFormat format) throws IOException {
        final var file = this.folder.resolve("out." + format.extensions().getFirst());
        assertEquals(Optional.of(format), ImageFormat.of(file));
        // black, white, transparent
        ImageFiles.write(PixelImage.create(48, 16, pixels -> {
            for (var i = 0; i < pixels.length; i++) {
                pixels[i] = new int[] {0xFF000000, 0xFFFFFFFF, 0}[i % 48 / 16];
            }
        }), file, format, 1);
        final var read = ImageFiles.read(file);
        assertEquals(48, read.width());
        assertEquals(0xFF000000, read.argb(4, 8));
        assertEquals(0xFFFFFFFF, read.argb(24, 8));
        if (Set.of(ImageFormat.PNG, ImageFormat.TIFF, ImageFormat.GIF).contains(format)) {
            assertEquals(0, read.argb(44, 8) >>> 24);
        } else {
            assertEquals(0xFFFFFFFF, read.argb(44, 8));
        }
        try (var files = Files.list(this.folder)) {
            assertEquals(List.of(file), files.toList());
        }
    }

    @Test
    void largeBlackAndWhiteImagesCanBeReadAgain() throws IOException {
        final var file = this.folder.resolve("large.WBMP");
        ImageFiles.write(SampleImage.LANDSCAPE.create(), file, ImageFormat.WBMP, 1);
        final var read = ImageFiles.read(file);
        assertEquals(SampleImage.LANDSCAPE.create().width(), read.width());
        assertEquals(SampleImage.LANDSCAPE.create().height(), read.height());
    }

    @Test
    void unexpectedFailuresOfTheWritersAreReported() {
        final var image = PixelImage.create(1, 1, _ -> { });
        final var file = this.folder.resolve("image.jpg");
        // there is no such quality
        assertThrows(IOException.class, () -> ImageFiles.write(image, file, ImageFormat.JPEG, 2));
        assertFalse(Files.exists(file));
    }

    @Test
    void imagesTooLargeForGifAreRejected() {
        final var file = this.folder.resolve("wide.gif");
        for (final var size : new int[][] {{65_536, 1}, {1, 65_536}}) {
            final var image = PixelImage.create(size[0], size[1], _ -> { });
            final var failure =
                    assertThrows(IOException.class, () -> ImageFiles.write(image, file, ImageFormat.GIF, 1));
            assertEquals("GIF allows at most 65,535 pixels per side", failure.getMessage());
            assertFalse(Files.exists(file));
        }
    }

    @ParameterizedTest
    @EnumSource(value = ImageFormat.class, names = {"PNG", "TIFF"})
    void losslessFormatsKeepEveryPixel(final ImageFormat format) throws IOException {
        final var image = SampleImage.SHAPES.create();
        final var file = this.folder.resolve("image");
        ImageFiles.write(image, file, format, 1);
        final var read = ImageFiles.read(file);
        for (var y = 0; y < image.height(); y++) {
            for (var x = 0; x < image.width(); x++) {
                assertEquals(image.argb(x, y), read.argb(x, y));
            }
        }
    }

    @Test
    void theQualityChangesTheSize() throws IOException {
        final var image = SampleImage.LANDSCAPE.create();
        final var file = this.folder.resolve("image.jpg");
        ImageFiles.write(image, file, ImageFormat.JPEG, 0.9);
        final var size = Files.size(file);
        ImageFiles.write(image, file, ImageFormat.JPEG, 0.2);
        assertTrue(Files.size(file) < size / 2);
    }

    @ParameterizedTest
    @EnumSource(SampleImage.class)
    void samplesAreAlwaysTheSame(final SampleImage sample) {
        assertEquals(sample.create(), sample.create());
        assertEquals(sample == SampleImage.SHAPES, ImageFiles.hasTransparency(sample.create()));
    }

    private static void fill(final BufferedImage image, final int color) {
        for (var y = 0; y < image.getHeight(); y++) {
            for (var x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, color);
            }
        }
    }

    private Path write(final BufferedImage image, final String format) throws IOException {
        final var file = this.folder.resolve("image." + format);
        assertTrue(ImageIO.write(image, format, file.toFile()));
        return file;
    }
}
