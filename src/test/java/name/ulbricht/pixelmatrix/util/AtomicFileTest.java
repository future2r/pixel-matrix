package name.ulbricht.pixelmatrix.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.abort;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class AtomicFileTest {

    @TempDir
    private Path folder;

    @Test
    void theLongestFileNameIsPossible() throws IOException {
        final var file = this.folder.resolve("a".repeat(251) + ".txt");
        AtomicFile.write(file, output -> output.write('x'));
        assertEquals("x", Files.readString(file));
    }

    @Test
    void aLinkStaysALink() throws IOException {
        final var file = Files.writeString(this.folder.resolve("a.txt"), "old");
        final var link = this.folder.resolve("link.txt");
        try {
            Files.createSymbolicLink(link, file);
        } catch (final IOException e) {
            // Windows allows links only to administrators and in the developer mode
            abort(e.toString());
        }
        AtomicFile.write(link, output -> output.write('x'));
        assertTrue(Files.isSymbolicLink(link));
        assertEquals("x", Files.readString(file));
    }

    @Test
    void aFailureKeepsTheOldContent() throws IOException {
        final var file = Files.writeString(this.folder.resolve("a.txt"), "old");
        assertThrows(IOException.class, () -> AtomicFile.write(file, output -> {
            output.write('x');
            throw new IOException("full");
        }));
        assertEquals("old", Files.readString(file));
        assertOnlyFile(file);
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aFailedReplacementKeepsTheOldContent() throws IOException {
        final var file = Files.writeString(this.folder.resolve("a.txt"), "old");
        final var locks = new ArrayList<InputStream>();
        try {
            assertThrows(IOException.class, () -> AtomicFile.write(file, output -> {
                try (var files = Files.newDirectoryStream(this.folder, "*.tmp")) {
                    // like a virus scanner: as long as this stream is open, the file cannot be moved
                    locks.add(new FileInputStream(files.iterator().next().toFile()));
                }
            }));
            assertEquals("old", Files.readString(file));
        } finally {
            for (final var lock : locks) {
                lock.close();
            }
        }
    }

    private void assertOnlyFile(final Path file) throws IOException {
        try (var files = Files.list(this.folder)) {
            assertEquals(List.of(file), files.toList());
        }
    }
}
