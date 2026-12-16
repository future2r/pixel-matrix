package name.ulbricht.pixelmatrix.preset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Matrix;

class PresetLibraryTest {

    private static final Chain CHAIN = new Chain(new Convolution(Matrix.center(3)));
    private static final Chain OTHER = new Chain(new Convolution(Matrix.center(5)));

    @TempDir
    private Path temporary;
    private Path folder;
    private PresetLibrary library;

    @BeforeEach
    void createLibrary() {
        this.folder = this.temporary.resolve("new").resolve("presets");
        this.library = new PresetLibrary(this.folder);
    }

    @Test
    void aMissingFolderIsEmpty() throws IOException {
        assertEquals(new PresetLibrary.Content(List.of(), List.of()), this.library.load());
        assertFalse(Files.exists(this.folder));
    }

    @Test
    void presetsAreSavedSortedReplacedAndDeleted() throws IOException {
        this.library.save("b", CHAIN);
        this.library.save("A?", CHAIN);
        this.library.save("A*", CHAIN);
        this.library.save("B", OTHER);
        assertEquals(List.of("A*", "A?", "B"), names());
        assertEquals(OTHER, this.library.find("b").orElseThrow().chain());
        this.library.delete(this.library.find("A?").orElseThrow());
        assertEquals(List.of("A*", "B"), names());
        try (var files = Files.list(this.folder)) {
            assertEquals(2, files.count());
        }
    }

    @Test
    void damagedFilesAreNamed() throws IOException {
        this.library.save("good", CHAIN);
        final var damaged = Files.writeString(this.folder.resolve("bad.json"), "{");
        Files.write(this.folder.resolve("encoding.json"), new byte[] {(byte) 0xFF});
        Files.writeString(this.folder.resolve("readme.txt"), "ignored");
        final var content = this.library.load();
        assertEquals(List.of("good"), names());
        assertEquals(2, content.damaged().size());
        assertEquals(damaged, content.damaged().getFirst().file());
        assertTrue(content.damaged().getFirst().reason().startsWith("no valid JSON"));
        assertEquals("the file is not in UTF-8", content.damaged().getLast().reason());
    }

    @Test
    void largeFilesAreNotRead() throws IOException {
        Files.createDirectories(this.folder);
        Files.writeString(this.folder.resolve("large.json"), " ".repeat((1 << 20) + 1));
        assertEquals("the file is too large", this.library.load().damaged().getFirst().reason());
    }

    @Test
    void exportedPresetsCanBeImported() throws IOException {
        final var file = this.temporary.resolve("exported.json");
        PresetLibrary.exportFile(BuiltInPresets.all().get(1), file);
        assertEquals("Mean 3 × 3", this.library.importFile(file));
        assertEquals("Mean 3 × 3 (2)", this.library.importFile(file));
        assertEquals(List.of("Mean 3 × 3", "Mean 3 × 3 (2)"), names());
        Files.writeString(file, "{}");
        assertThrows(IOException.class, () -> this.library.importFile(file));
        assertEquals(2, names().size());
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            Soft sepia, Soft sepia
            a/b:c.d, a_b_c_d
            ..\\x, ___x
            Größe, Größe
            con, con_
            LPT1, LPT1_
            ' x ', x
            """)
    void fileNames(final String name, final String expected) {
        assertEquals(expected, PresetLibrary.toFileName(name));
    }

    private List<String> names() throws IOException {
        return this.library.load().presets().stream().map(Preset::name).toList();
    }
}
