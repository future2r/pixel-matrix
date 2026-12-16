package name.ulbricht.pixelmatrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ArchitectureTest {

    private static final Path SOURCES = Path.of("src/main/java/name/ulbricht/pixelmatrix");

    @ParameterizedTest
    @ValueSource(strings = {"matrix", "engine", "image", "preset", "settings", "util"})
    void calculationDoesNotKnowJavaFx(final String folder) throws IOException {
        assertFalse(filesWith(SOURCES.resolve(folder), "package ").isEmpty());
        assertEquals(List.of(), filesWith(SOURCES.resolve(folder), "javafx."));
    }

    @Test
    void onlyTheVectorEngineUsesTheVectorApi() throws IOException {
        assertEquals(List.of("VectorEngine.java"), filesWith(SOURCES, "import jdk.incubator.vector"));
    }

    @Test
    void onlyOneClassUsesTheJsonLibrary() throws IOException {
        assertEquals(List.of("PresetJson.java"), filesWith(SOURCES, "import jakarta.json"));
    }

    private static List<String> filesWith(final Path folder, final String text) throws IOException {
        try (var files = Files.walk(folder)) {
            return files.filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> read(file).contains(text))
                    .map(file -> file.getFileName().toString())
                    .toList();
        }
    }

    private static String read(final Path file) {
        try {
            return Files.readString(file);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
