package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class AboutViewModelTest {

    @Test
    void theValuesAreShownAsTheyAre() {
        final var about = new AboutViewModel(Optional.of("1.2.3"), "27.0.1+7", "27.0.1", "Windows 11", "10.0",
                "amd64");
        assertEquals("Version 1.2.3", about.getVersionText());
        assertEquals("27.0.1+7", about.getJavaText());
        assertEquals("27.0.1", about.getJavaFxText());
        assertEquals("Windows 11 10.0 (amd64)", about.getSystemText());
    }

    @Test
    void withoutVersionItIsADevelopmentVersion() {
        assertEquals("Development version",
                new AboutViewModel(Optional.empty(), "27", "27", "Linux", "6.8", "aarch64").getVersionText());
        assertEquals("Development version",
                new AboutViewModel(Optional.of(" "), "27", "27", "Linux", "6.8", "aarch64").getVersionText());
    }

    @Test
    void anUnknownJavaFxVersionIsNamedSo() {
        assertEquals("unknown", new AboutViewModel(Optional.empty(), "27", null, "Linux", "6.8", "x86_64")
                .getJavaFxText());
    }

    @Test
    void theRunningApplicationHasAllValues() {
        final var about = new AboutViewModel();
        assertEquals(Runtime.version().toString(), about.getJavaText());
        assertFalse(about.getVersionText().isBlank());
        assertFalse(about.getJavaFxText().isBlank());
        assertFalse(about.getSystemText().contains("null"));
    }
}
