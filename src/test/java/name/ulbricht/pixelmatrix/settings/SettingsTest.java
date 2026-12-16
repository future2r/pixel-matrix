package name.ulbricht.pixelmatrix.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SettingsTest {

    @BeforeEach
    void reset() {
        InMemoryPreferencesFactory.reset();
    }

    @Test
    void nothingIsStoredAtFirst() {
        assertEquals(Optional.empty(), new Settings().getLastFolder());
        assertEquals(List.of(), new Settings().getRecentFiles());
    }

    @Test
    void valuesAreStored() {
        final var files = IntStream.range(0, 12).mapToObj(i -> Path.of("folder", "image" + i)).toList();
        new Settings().setLastFolder(Path.of("folder"));
        new Settings().setRecentFiles(files);
        assertEquals(Optional.of(Path.of("folder")), new Settings().getLastFolder());
        assertEquals(files.subList(0, 10), new Settings().getRecentFiles());
        new Settings().setRecentFiles(files.subList(0, 2));
        assertEquals(files.subList(0, 2), new Settings().getRecentFiles());
    }
}
