package name.ulbricht.pixelmatrix.image;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/// The formats images can be saved in.
public enum ImageFormat {

    /// Lossless, with transparency.
    PNG("png"),

    /// With losses that depend on the quality, without transparency.
    JPEG("jpg", "jpeg"),

    /// Lossless, with transparency.
    TIFF("tif", "tiff"),

    /// Lossless, without transparency.
    BMP("bmp"),

    /// At most 256 colors; pixels are either transparent or not.
    GIF("gif"),

    /// Black and white.
    WBMP("wbmp");

    private final List<String> extensions;

    ImageFormat(final String... extensions) {
        this.extensions = List.of(extensions);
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
