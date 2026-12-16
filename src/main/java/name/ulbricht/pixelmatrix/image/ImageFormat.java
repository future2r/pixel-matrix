package name.ulbricht.pixelmatrix.image;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/// The formats images can be saved in.
public enum ImageFormat {

    /// Lossless, with transparency.
    PNG(true, "png"),

    /// With losses that depend on the quality, without transparency.
    JPEG(false, "jpg", "jpeg"),

    /// Lossless, with transparency.
    TIFF(true, "tif", "tiff"),

    /// Lossless, without transparency.
    BMP(false, "bmp"),

    /// At most 256 colors; pixels are either transparent or not.
    GIF(true, "gif"),

    /// Black and white.
    WBMP(false, "wbmp");

    private final boolean transparent;
    private final List<String> extensions;

    ImageFormat(final boolean transparent, final String... extensions) {
        this.transparent = transparent;
        this.extensions = List.of(extensions);
    }

    /// {@return whether the format knows transparent pixels; otherwise they are put on white}
    public boolean isTransparent() {
        return this.transparent;
    }

    /// {@return the file name extensions without dot, the usual one first}
    public List<String> extensions() {
        return this.extensions;
    }

    /// {@return the format that fits the extension of a file name, or empty}
    ///
    /// @param file the file
    public static Optional<ImageFormat> of(final Path file) {
        final var name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(format -> format.extensions.stream().anyMatch(extension -> name.endsWith("." + extension)))
                .findFirst();
    }
}
