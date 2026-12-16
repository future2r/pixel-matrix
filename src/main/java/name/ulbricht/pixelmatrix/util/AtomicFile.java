package name.ulbricht.pixelmatrix.util;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/// Writes files so that a failure leaves the old content untouched.
public final class AtomicFile {

    /// Writes the content of a file.
    @FunctionalInterface
    public interface Content {

        /// Writes the content.
        ///
        /// @param output the target; does not have to be closed
        /// @throws IOException if writing fails
        void writeTo(OutputStream output) throws IOException;
    }

    private AtomicFile() {
    }

    /// Writes a file next to its target and then puts it in its place.
    ///
    /// @param target  the file to create or replace
    /// @param content writes the content
    /// @throws IOException if writing fails; the target is unchanged then
    public static void write(final Path target, final Content content) throws IOException {
        // a link to an existing file stays a link
        final var file = Files.exists(target) ? target.toRealPath() : target.toAbsolutePath();
        // without the name of the target, which may already have the largest possible length
        final var temporary = file.resolveSibling(UUID.randomUUID() + ".tmp");
        try {
            try (var output = Files.newOutputStream(temporary, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE)) {
                content.writeTo(output);
            }
            // without this option, Windows deletes the old file first, and it is lost if the new one cannot be moved
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
