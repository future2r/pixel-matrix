package name.ulbricht.pixelmatrix.engine;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;

/// An immutable image with 8 bits each for alpha, red, green and blue.
public final class PixelImage {

    private final int width;
    private final int height;
    private final int[] pixels;

    private PixelImage(final int width, final int height, final int[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    /// Creates an image from a copy of its pixels.
    ///
    /// @param width  the number of columns, at least 1
    /// @param height the number of rows, at least 1
    /// @param pixels the pixels row by row, as `0xAARRGGBB`, colors not multiplied by alpha
    /// @return the image
    /// @throws IllegalArgumentException if the number of pixels does not fit the size
    public static PixelImage of(final int width, final int height, final int[] pixels) {
        return wrap(width, height, pixels.clone());
    }

    /// Creates an image whose pixels are written by the caller, which saves a copy of a large array.
    ///
    /// @param width  the number of columns, at least 1
    /// @param height the number of rows, at least 1
    /// @param writer writes the pixels into the array, row by row, as `0xAARRGGBB`; must not keep the array
    /// @return the image
    /// @throws IllegalArgumentException if the image has no pixels or more than an array can hold
    public static PixelImage create(final int width, final int height, final Consumer<int[]> writer) {
        if (width < 1 || height < 1 || (long) width * height > Integer.MAX_VALUE - 8) {
            throw new IllegalArgumentException("An image of " + width + " x " + height + " is not possible");
        }
        final var pixels = new int[width * height];
        writer.accept(pixels);
        return new PixelImage(width, height, pixels);
    }

    /// Like [#of(int, int, int\[\])], but without the copy: the caller must not change the array afterwards.
    static PixelImage wrap(final int width, final int height, final int[] pixels) {
        if (width < 1 || height < 1 || (long) width * height != pixels.length) {
            throw new IllegalArgumentException(
                    "An image of " + width + " x " + height + " does not have " + pixels.length + " pixels");
        }
        return new PixelImage(width, height, pixels);
    }

    /// {@return the number of columns}
    public int width() {
        return this.width;
    }

    /// {@return the number of rows}
    public int height() {
        return this.height;
    }

    /// {@return a pixel as `0xAARRGGBB`}
    ///
    /// @param x the column, from 0 at the left
    /// @param y the row, from 0 at the top
    public int argb(final int x, final int y) {
        Objects.checkIndex(x, this.width);
        Objects.checkIndex(y, this.height);
        return this.pixels[y * this.width + x];
    }

    /// The pixels themselves, only for reading.
    int[] pixels() {
        return this.pixels;
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof final PixelImage image && this.width == image.width
                && Arrays.equals(this.pixels, image.pixels);
    }

    @Override
    public int hashCode() {
        return 31 * this.width + Arrays.hashCode(this.pixels);
    }

    @Override
    public String toString() {
        return "PixelImage[" + this.width + " x " + this.height + "]";
    }
}
