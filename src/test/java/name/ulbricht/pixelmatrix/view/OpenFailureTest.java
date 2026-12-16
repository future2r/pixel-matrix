package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.EOFException;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import name.ulbricht.pixelmatrix.image.UnsupportedImageException;

class OpenFailureTest {

    private static final Path FILE = Path.of("folder", "image.png");

    @Test
    void theMessageNamesFileAndReason() {
        assertEquals("image.png: file not found", message(new NoSuchFileException("x")));
        assertEquals("image.png: unknown image format", message(new UnsupportedImageException(FILE)));
        assertEquals("image.png: not enough memory", message(new OutOfMemoryError()));
        assertEquals("image.png: cannot be read (broken)", message(new IOException("broken")));
    }

    @Test
    void reasonsWithoutMessageAndFilesWithoutNameAreDescribed() {
        assertEquals("image.png: cannot be read (EOFException)", message(new EOFException()));
        final var root = FILE.toAbsolutePath().getRoot();
        assertEquals(root + ": file not found", new OpenFailure(root, new NoSuchFileException("x")).message());
    }

    private static String message(final Throwable cause) {
        return new OpenFailure(FILE, cause).message();
    }
}
