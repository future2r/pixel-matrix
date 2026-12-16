package name.ulbricht.pixelmatrix.matrix;

/// What a matrix finds outside of the image.
public enum EdgeMode {

    /// The nearest pixel of the image.
    REPEAT,

    /// The image mirrored at its outermost pixel, which is not repeated.
    MIRROR,

    /// The opposite side of the image.
    WRAP,

    /// Black.
    BLACK;

    /// The result of [#resolve(int, int)] for a black pixel outside of the image.
    public static final int OUTSIDE = -1;

    /// {@return the position inside the image that stands for a position, or [#OUTSIDE] for black}
    ///
    /// @param position a row or column, inside or outside of the image
    /// @param length   the number of rows or columns of the image, at least 1
    public int resolve(final int position, final int length) {
        if (position >= 0 && position < length) {
            return position;
        }
        return switch (this) {
            case REPEAT -> Math.clamp(position, 0, length - 1);
            case MIRROR -> mirror(position, length);
            case WRAP -> Math.floorMod(position, length);
            case BLACK -> OUTSIDE;
        };
    }

    private static int mirror(final int position, final int length) {
        if (length == 1) {
            return 0;
        }
        final var period = 2 * (length - 1);
        final var offset = Math.floorMod(position, period);
        return offset < length ? offset : period - offset;
    }
}
