package name.ulbricht.pixelmatrix.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PixelImageTest {

    @Test
    void pixelsAreCopiedAndReadRowByRow() {
        final var pixels = new int[] {1, 2, 3, 4, 5, 6};
        final var image = PixelImage.of(3, 2, pixels);
        pixels[5] = 0;
        assertEquals(6, image.argb(2, 1));
        assertEquals(4, image.argb(0, 1));
    }

    @Test
    void theSizeMustFitThePixels() {
        assertThrows(IllegalArgumentException.class, () -> PixelImage.of(2, 2, new int[3]));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.of(0, 2, new int[0]));
        assertThrows(IllegalArgumentException.class, () -> PixelImage.of(65_536, 65_536, new int[0]));
    }

    @Test
    void positionsOutsideAreRejected() {
        final var image = PixelImage.of(3, 2, new int[6]);
        assertThrows(IndexOutOfBoundsException.class, () -> image.argb(3, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> image.argb(0, 2));
    }

    @Test
    void theSizeIsPartOfTheEquality() {
        assertEquals(PixelImage.of(3, 2, new int[6]), PixelImage.of(3, 2, new int[6]));
        assertNotEquals(PixelImage.of(3, 2, new int[6]), PixelImage.of(2, 3, new int[6]));
    }
}
