package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import javafx.geometry.Rectangle2D;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;
import name.ulbricht.pixelmatrix.settings.Settings;
import name.ulbricht.pixelmatrix.settings.WindowBounds;

class WindowPlacementTest {

    private static final List<Rectangle2D> SCREENS =
            List.of(new Rectangle2D(0, 0, 1920, 1040), new Rectangle2D(-1280, 100, 1280, 984));

    @BeforeEach
    void resetSettings() {
        InMemoryPreferencesFactory.reset();
    }

    @ParameterizedTest
    @CsvSource({
        "100, 100, true",
        "-7, 0, true",
        "1800, 500, true",
        "1801, 500, false",
        "-1200, 120, true",
        "-1200, 50, false",
        "0, 1030, false",
        "0, -50, false",
        "3000, 100, false"
    })
    void theTitleBarMustBeOnAScreen(final double x, final double y, final boolean expected) {
        assertEquals(expected, WindowPlacement.isReachable(new WindowBounds(x, y, 800, 600, false), SCREENS));
    }

    @Test
    void theWindowReturnsToItsPlace() throws Exception {
        final var first = FxThread.call(() -> {
            final var stage = new Stage();
            WindowPlacement.install(stage, new Settings());
            stage.show();
            stage.setX(40);
            stage.setY(30);
            stage.setWidth(500);
            stage.setHeight(400);
            return stage;
        });
        FxThread.run(() -> {
            first.hide();
            final var stage = new Stage();
            WindowPlacement.install(stage, new Settings());
            assertEquals(List.of(40.0, 30.0, 500.0, 400.0),
                    List.of(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight()));
            assertFalse(stage.isMaximized());
        });
    }

    @Test
    void aMaximizedWindowKeepsItsNormalPlace() throws Exception {
        final var bounds = new WindowBounds(40, 30, 500, 400, true);
        new Settings().setWindowBounds(bounds);
        final var stage = FxThread.call(() -> {
            final var shown = new Stage();
            WindowPlacement.install(shown, new Settings());
            shown.show();
            return shown;
        });
        FxThread.run(() -> {
            assertTrue(stage.isMaximized());
            assertTrue(stage.getWidth() > 500);
            stage.hide();
            assertEquals(Optional.of(bounds), new Settings().getWindowBounds());
        });
    }
}
