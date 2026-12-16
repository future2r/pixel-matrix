package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class ViewportTest {

    private static final Viewport VIEW = Viewport.of(1000, 500).resized(400, 300);

    @Test
    void aViewStartsInTheCenterOfTheImage() {
        assertEquals(Optional.of(new Pixel(300, 100)), VIEW.pixelAt(0, 0));
        assertEquals(Optional.of(new Pixel(500, 250)), VIEW.pixelAt(200, 150));
        assertEquals(300, VIEW.section().left());
        assertEquals(100, VIEW.section().top());
    }

    @Test
    void outsideOfTheImageThereIsNoPixel() {
        final var fitted = VIEW.fitted(1);
        // the image covers the rows 50 to 250
        assertEquals(Optional.empty(), fitted.pixelAt(200, 49));
        assertEquals(Optional.of(new Pixel(500, 0)), fitted.pixelAt(200, 50));
        assertEquals(Optional.of(new Pixel(500, 497)), fitted.pixelAt(200, 249));
        assertEquals(Optional.empty(), fitted.pixelAt(200, 250));
    }

    @Test
    void fittingShowsTheWholeImage() {
        assertEquals(0.4, VIEW.dragged(50, 50).fitted(1).zoom());
        final var small = Viewport.of(100, 100).resized(400, 300);
        assertEquals(1, small.fitted(1).zoom());
        assertEquals(3, small.fitted(Viewport.MAX_ZOOM).zoom());
        assertEquals(0.025, Viewport.of(40_000, 10).resized(1000, 800).fitted(1).zoom());
    }

    @Test
    void zoomingKeepsThePixelUnderTheAnchor() {
        final var zoomed = VIEW.zoomed(4, 100, 50);
        assertEquals(4, zoomed.zoom());
        assertEquals(VIEW.pixelAt(100, 50), zoomed.pixelAt(100, 50));
    }

    @Test
    void draggingMovesTheImageWithThePointer() {
        final var dragged = VIEW.zoomed(2).dragged(30, -20);
        assertEquals(VIEW.zoomed(2).pixelAt(100, 100), dragged.pixelAt(130, 80));
    }

    @Test
    void theCenterStaysInTheImage() {
        final var dragged = VIEW.dragged(10_000, -10_000);
        assertEquals(0, dragged.centerX());
        assertEquals(500, dragged.centerY());
    }

    @Test
    void theZoomIsLimited() {
        assertEquals(Viewport.MIN_ZOOM, VIEW.zoomed(0).zoom());
        assertEquals(Viewport.MAX_ZOOM, VIEW.zoomed(1000, 0, 0).zoom());
    }
}
