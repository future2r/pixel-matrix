package name.ulbricht.pixelmatrix.engine;

import java.util.Arrays;
import java.util.stream.IntStream;

/// Scales a section of an image for the screen.
///
/// Enlarged pixels keep hard edges; reduced images show the average of the covered pixels. Transparent parts
/// of the image lie on a checkerboard, and everything outside of the image stays transparent.
public final class ImageRenderer {

    /// The zoom from which on the pixel grid can be shown.
    public static final double MIN_GRID_ZOOM = 8;

    private static final int CHECKER_SIZE = 8;
    private static final int CHECKER_LIGHT = 0xFF;
    private static final int CHECKER_DARK = 0xCC;
    private static final double GRID_OPACITY = 0.35;

    private ImageRenderer() {
    }

    /// Draws a section.
    ///
    /// @param image   the image
    /// @param section the section to draw
    /// @param grid    whether to draw lines between the pixels if the zoom is large enough
    /// @param target  the screen pixels row by row, as `0xAARRGGBB`; either opaque or 0
    public static void render(final PixelImage image, final ImageSection section, final boolean grid,
            final int[] target) {
        if (target.length < section.width() * section.height()) {
            throw new IllegalArgumentException("The target is too small");
        }
        if (section.zoom() >= 1) {
            enlarge(image, section, grid && section.zoom() >= MIN_GRID_ZOOM, target);
        } else {
            reduce(image, section, ImageRenderer::onChecker, target);
        }
    }

    /// {@return a smaller copy of an image, which stays transparent where the image is}
    ///
    /// @param image  the image
    /// @param zoom   the number of pixels of the copy per image pixel, less than 1
    /// @param width  the number of columns of the copy
    /// @param height the number of rows of the copy
    public static PixelImage shrink(final PixelImage image, final double zoom, final int width, final int height) {
        return PixelImage.create(width, height, pixels -> reduce(image, new ImageSection(0, 0, zoom, width, height),
                (sums, index, scale, _, _) -> average(sums, index, scale), pixels));
    }

    private static void enlarge(final PixelImage image, final ImageSection section, final boolean grid,
            final int[] target) {
        // one more entry than needed at the front, to find the first screen pixel of each image pixel
        final var columns = positions(section.left(), section.zoom(), section.width());
        final var rows = positions(section.top(), section.zoom(), section.height());
        final var width = section.width();
        IntStream.range(0, section.height()).parallel().forEach(y -> {
            final var row = rows[y + 1];
            final var start = y * width;
            if (row < 0 || row >= image.height()) {
                Arrays.fill(target, start, start + width, 0);
                return;
            }
            final var pixels = image.pixels();
            final var rowStart = row * image.width();
            final var isNewRow = rows[y] != row;
            for (var x = 0; x < width; x++) {
                final var column = columns[x + 1];
                if (column < 0 || column >= image.width()) {
                    target[start + x] = 0;
                } else {
                    final var pixel = opaque(pixels[rowStart + column], x, y);
                    final var isOnLine = grid && (isNewRow || columns[x] != column);
                    target[start + x] = isOnLine ? gridLine(pixel) : pixel;
                }
            }
        });
    }

    private static int[] positions(final double start, final double zoom, final int length) {
        return IntStream.range(-1, length)
                .map(position -> (int) Math.floor(start + (position + 0.5) / zoom))
                .toArray();
    }

    private static int opaque(final int pixel, final int x, final int y) {
        final var alpha = pixel >>> 24;
        if (alpha == 0xFF) {
            return pixel;
        }
        final var background = checker(x, y) * (0xFF - alpha);
        return argb(((pixel >> 16 & 0xFF) * alpha + background) / 255f,
                ((pixel >> 8 & 0xFF) * alpha + background) / 255f,
                ((pixel & 0xFF) * alpha + background) / 255f);
    }

    /// Darkens light pixels and lightens dark ones, so that the line is visible on every color.
    private static int gridLine(final int pixel) {
        final var red = pixel >> 16 & 0xFF;
        final var green = pixel >> 8 & 0xFF;
        final var blue = pixel & 0xFF;
        final var line = 2 * red + 5 * green + blue > 8 * 127 ? 0 : 255;
        return argb((float) (red + (line - red) * GRID_OPACITY), (float) (green + (line - green) * GRID_OPACITY),
                (float) (blue + (line - blue) * GRID_OPACITY));
    }

    /// Makes a pixel out of sums of red, green, blue, each multiplied by alpha, and of alpha.
    @FunctionalInterface
    private interface Average {

        /// @param sums  the sums of one row
        /// @param index the position of the sums of the pixel
        /// @param scale the sum of alpha of an opaque pixel
        /// @param x     the column of the pixel
        /// @param y     the row of the pixel
        int of(float[] sums, int index, float scale, int x, int y);
    }

    private static void reduce(final PixelImage image, final ImageSection section, final Average average,
            final int[] target) {
        final var width = section.width();
        final var columns = new Span[width];
        Arrays.setAll(columns, x -> Span.of(section.left(), section.zoom(), x, image.width()));
        IntStream.range(0, section.height()).parallel().forEach(y -> {
            final var rows = Span.of(section.top(), section.zoom(), y, image.height());
            // sums of red, green, blue, each multiplied by alpha, and of alpha
            final var sums = new float[4 * width];
            for (var row = rows.first(); row < rows.end(); row++) {
                addRow(image.pixels(), row * image.width(), columns, rows.weight(row), sums);
            }
            for (var x = 0; x < width; x++) {
                final var area = columns[x].size() * rows.size();
                target[y * width + x] = area <= 0 ? 0 : average.of(sums, 4 * x, area * 255, x, y);
            }
        });
    }

    private static void addRow(final int[] pixels, final int start, final Span[] columns, final float rowWeight,
            final float[] sums) {
        for (var x = 0; x < columns.length; x++) {
            final var span = columns[x];
            var red = 0f;
            var green = 0f;
            var blue = 0f;
            var alpha = 0f;
            for (var column = span.first(); column < span.end(); column++) {
                final var pixel = pixels[start + column];
                final var weight = span.weight(column) * (pixel >>> 24);
                red += weight * (pixel >> 16 & 0xFF);
                green += weight * (pixel >> 8 & 0xFF);
                blue += weight * (pixel & 0xFF);
                alpha += weight;
            }
            sums[4 * x] += red * rowWeight;
            sums[4 * x + 1] += green * rowWeight;
            sums[4 * x + 2] += blue * rowWeight;
            sums[4 * x + 3] += alpha * rowWeight;
        }
    }

    private static int average(final float[] sums, final int index, final float scale) {
        final var alpha = sums[index + 3];
        return alpha <= 0 ? 0 : round(255 * alpha / scale) << 24
                | argb(sums[index] / alpha, sums[index + 1] / alpha, sums[index + 2] / alpha) & 0xFFFFFF;
    }

    private static int onChecker(final float[] sums, final int index, final float scale, final int x, final int y) {
        final var background = checker(x, y) * Math.max(0, 1 - sums[index + 3] / scale);
        return argb(sums[index] / scale + background, sums[index + 1] / scale + background,
                sums[index + 2] / scale + background);
    }

    private static int checker(final int x, final int y) {
        return (x / CHECKER_SIZE + y / CHECKER_SIZE) % 2 == 0 ? CHECKER_LIGHT : CHECKER_DARK;
    }

    private static int argb(final float red, final float green, final float blue) {
        return 0xFF000000 | round(red) << 16 | round(green) << 8 | round(blue);
    }

    private static int round(final float value) {
        return Math.min(255, (int) (value + 0.5f));
    }

    /// The image pixels one screen pixel covers in one direction.
    ///
    /// @param first       the first image pixel
    /// @param end         the image pixel after the last one
    /// @param firstWeight the covered share of the first image pixel
    /// @param lastWeight  the covered share of the last image pixel, if it is not the first one
    /// @param size        the covered length in image pixels; 0 outside of the image
    private record Span(int first, int end, float firstWeight, float lastWeight, float size) {

        private static final Span NONE = new Span(0, 0, 0, 0, 0);

        static Span of(final double start, final double zoom, final int position, final int length) {
            final var from = Math.max(0, start + position / zoom);
            final var to = Math.min(length, start + (position + 1) / zoom);
            if (to <= from) {
                return NONE;
            }
            final var first = (int) from;
            final var end = (int) Math.ceil(to);
            return new Span(first, end, (float) (Math.min(first + 1, to) - from), (float) (to - (end - 1)),
                    (float) (to - from));
        }

        float weight(final int position) {
            if (position == this.first) {
                return this.firstWeight;
            }
            return position == this.end - 1 ? this.lastWeight : 1;
        }
    }
}
