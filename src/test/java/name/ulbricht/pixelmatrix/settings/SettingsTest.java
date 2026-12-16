package name.ulbricht.pixelmatrix.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.prefs.Preferences;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.settings.Settings.Side;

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

    @Test
    void theViewIsStored() {
        final var bounds = new WindowBounds(-100.5, 20, 800, 600, true);
        assertEquals(Optional.empty(), new Settings().getWindowBounds());
        assertEquals(OptionalDouble.empty(), new Settings().getWidth(Side.LIBRARY));
        assertEquals(Appearance.SYSTEM, new Settings().getAppearance());
        assertEquals(EngineType.preferred(), new Settings().getEngineType());
        assertTrue(new Settings().isVisible(Side.LIBRARY));
        assertTrue(new Settings().isGridVisible());

        final var settings = new Settings();
        settings.setWindowBounds(bounds);
        settings.setWidth(Side.LIBRARY, 200);
        settings.setVisible(Side.LIBRARY, false);
        settings.setGridVisible(false);
        settings.setAppearance(Appearance.DARK);
        settings.setEngineType(EngineType.JAVA);
        assertEquals(Optional.of(bounds), new Settings().getWindowBounds());
        assertEquals(OptionalDouble.of(200), new Settings().getWidth(Side.LIBRARY));
        assertEquals(OptionalDouble.empty(), new Settings().getWidth(Side.LABORATORY));
        assertFalse(new Settings().isVisible(Side.LIBRARY));
        assertTrue(new Settings().isVisible(Side.LABORATORY));
        assertFalse(new Settings().isGridVisible());
        assertEquals(Appearance.DARK, new Settings().getAppearance());
        assertEquals(EngineType.JAVA, new Settings().getEngineType());
    }

    @Test
    void unknownValuesAreIgnored() {
        final var node = Preferences.userRoot().node("name/ulbricht/pixel-matrix");
        node.put("appearance", "PINK");
        node.put("engine", "STEAM");
        node.put("window.x", "left");
        node.put("library.width", "-3");
        assertEquals(Appearance.SYSTEM, new Settings().getAppearance());
        assertEquals(EngineType.preferred(), new Settings().getEngineType());
        assertEquals(Optional.empty(), new Settings().getWindowBounds());
        assertEquals(OptionalDouble.empty(), new Settings().getWidth(Side.LIBRARY));
    }
}
