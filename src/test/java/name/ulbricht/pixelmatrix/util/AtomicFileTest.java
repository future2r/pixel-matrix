package name.ulbricht.pixelmatrix.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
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
    void aFailureKeepsTheOldContent() throws IOException {
        final var file = Files.writeString(this.folder.resolve("a.txt"), "old");
        assertThrows(IOException.class, () -> AtomicFile.write(file, output -> {
            output.write('x');
            throw new IOException("full");
        }));
        assertEquals("old", Files.readString(file));
        try (var files = Files.list(this.folder)) {
            assertEquals(List.of(file), files.toList());
        }
    }
}
