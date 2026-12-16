package name.ulbricht.pixelmatrix.image;

import java.io.IOException;
import java.nio.file.Path;

/// Reports a file that has none of the known image formats.
public final class UnsupportedImageException extends IOException {

    private static final long serialVersionUID = 1L;

    /// Creates the exception.
    ///
    /// @param file the file
    public UnsupportedImageException(final Path file) {
        super("Unknown image format: " + file);
    }
}
