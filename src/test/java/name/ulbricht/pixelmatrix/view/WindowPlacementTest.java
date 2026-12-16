package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import javafx.geometry.Rectangle2D;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import name.ulbricht.pixelmatrix.settings.WindowBounds;

class WindowPlacementTest {

    private static final List<Rectangle2D> SCREENS =
            List.of(new Rectangle2D(0, 0, 1920, 1040), new Rectangle2D(-1280, 100, 1280, 984));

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
}
