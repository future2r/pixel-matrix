package name.ulbricht.pixelmatrix.view;

import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Objects;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.image.UnsupportedImageException;

/// A file that could not be opened.
///
/// @param file  the file
/// @param cause the reason
public record OpenFailure(Path file, Throwable cause) {

    /// {@return the name of the file and the reason, for the user}
    public String message() {
        final var name = Objects.requireNonNullElse(this.file.getFileName(), this.file);
        return switch (this.cause) {
            case UnsupportedImageException _ -> Messages.format("open.failed.unsupported", name);
            case NoSuchFileException _ -> Messages.format("open.failed.missing", name);
            case OutOfMemoryError _ -> Messages.format("open.failed.memory", name);
            default -> Messages.format("open.failed.other", name, Messages.describe(this.cause));
        };
    }
}
