package name.ulbricht.pixelmatrix.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PixelImageTest {

    @Test
    void pixelsAreReadRowByRow() {
        final var image = PixelImage.wrap(3, 2, new int[] {1, 2, 3, 4, 5, 6});
        assertEquals(6, image.argb(2, 1));
        assertEquals(4, image.argb(0, 1));
    }

    @Test
    void theSizeMustFitThePixels() {
        assertThrows(IllegalArgumentException.class, () -> PixelImage.wrap(2, 2, new int[3]));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.wrap(0, 2, new int[0]));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.wrap(65_536, 65_536, new int[0]));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.create(1, 0, _ -> { }));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.create(65_536, 65_536, _ -> { }));
    }

    @Test
    void positionsOutsideAreRejected() {
        final var image = PixelImage.wrap(3, 2, new int[6]);
        assertThrows(IndexOutOfBoundsException.class, () -> image.argb(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> image.argb(0, 2));
    }

    @Test
    void theSizeIsPartOfTheEquality() {
        assertEquals(PixelImage.wrap(3, 2, new int[6]), PixelImage.wrap(3, 2, new int[6]));
        assertNotEquals(PixelImage.wrap(3, 2, new int[6]), PixelImage.wrap(2, 3, new int[6]));
    }
}
