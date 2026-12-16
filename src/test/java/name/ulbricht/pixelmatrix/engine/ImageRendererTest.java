package name.ulbricht.pixelmatrix.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class ImageRendererTest {

    private static final int BLACK = 0xFF000000;
    private static final int GRAY = 0xFF808080;
    private static final int WHITE = 0xFFFFFFFF;
    private static final PixelImage PAIR = PixelImage.wrap(2, 1, new int[] {BLACK, WHITE});

    @Test
    void originalSizeShowsThePixelsAndLeavesTheOutsideTransparent() {
        assertArrayEquals(new int[] {0, BLACK, WHITE, 0}, render(PAIR, new ImageSection(-1, 0, 1, 4, 1), true));
    }

    @Test
    void enlargedPixelsHaveHardEdges() {
        assertArrayEquals(new int[] {BLACK, BLACK, BLACK, WHITE, WHITE, WHITE, 0},
                render(PAIR, new ImageSection(0, 0, 3, 7, 1), true));
    }

    @Test
    void reducedImagesShowTheAverage() {
        assertArrayEquals(new int[] {GRAY, 0}, render(PAIR, new ImageSection(0, 0, 0.5, 2, 1), false));
        // the first screen pixel covers the black pixel and half of the white one
        final var three = PixelImage.wrap(3, 1, new int[] {BLACK, WHITE, WHITE});
        assertArrayEquals(new int[] {0xFF555555, WHITE}, render(three, new ImageSection(0, 0, 2.0 / 3, 2, 1), false));
    }

    @Test
    void rowsAreReducedLikeColumns() {
        final var three = PixelImage.wrap(1, 3, new int[] {BLACK, WHITE, WHITE});
        assertArrayEquals(new int[] {0xFF555555, WHITE, 0},
                render(three, new ImageSection(0, 0, 2.0 / 3, 1, 3), false));
        assertArrayEquals(new int[] {0, GRAY}, render(PixelImage.wrap(1, 2, new int[] {BLACK, WHITE}),
                new ImageSection(0, -2, 0.5, 1, 2), false));
    }

    @Test
    void halfTransparentPixelsAreMixedWithTheCheckerboard() {
        final var image = PixelImage.wrap(1, 1, new int[] {0x80000000});
        assertArrayEquals(new int[] {0xFF7F7F7F}, render(image, new ImageSection(0, 0, 1, 1, 1), false));
    }

    @Test
    void transparentPixelsDoNotColorTheAverage() {
        final var image = PixelImage.wrap(2, 1, new int[] {0x00FF0000, BLACK});
        // half black, half checkerboard, which is white in the corner
        assertArrayEquals(new int[] {GRAY}, render(image, new ImageSection(0, 0, 0.5, 1, 1), false));
    }

    @Test
    void transparentPixelsShowTheCheckerboard() {
        final var pixels = render(PixelImage.wrap(1, 1, new int[] {0}), new ImageSection(0, 0, 16, 16, 16), false);
        assertEquals(WHITE, pixels[0]);
        assertEquals(0xFFCCCCCC, pixels[8]);
        assertEquals(WHITE, pixels[8 * 16 + 8]);
    }

    @Test
    void aSmallerCopyStaysTransparent() {
        final var image = PixelImage.wrap(6, 1, new int[] {0x00FF0000, BLACK, 0, 0, BLACK, WHITE});
        assertEquals(PixelImage.wrap(3, 1, new int[] {0x80000000, 0, GRAY}), ImageRenderer.shrink(image, 0.5, 3, 1));
    }

    @Test
    void theGridMarksTheFirstScreenPixelOfEachPixel() {
        final var image = PixelImage.wrap(2, 1, new int[] {GRAY, GRAY});
        final var pixels = render(image, new ImageSection(0, 0, 8, 16, 8), true);
        for (var x = 0; x < 16; x++) {
            assertNotEquals(GRAY, pixels[x], "upper edge");
            assertEquals(x % 8 == 0, pixels[3 * 16 + x] != GRAY, "column " + x);
        }
        assertEquals(GRAY, render(image, new ImageSection(0, 0, 8, 16, 8), false)[0]);
        assertEquals(GRAY, render(image, new ImageSection(0, 0, 7.9, 16, 8), true)[0]);
    }

    private static int[] render(final PixelImage image, final ImageSection section, final boolean grid) {
        final var target = new int[section.width() * section.height()];
        Arrays.fill(target, 0x12345678);
        ImageRenderer.render(image, section, grid, target);
        return target;
    }
}
