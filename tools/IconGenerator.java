import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import javax.imageio.ImageIO;

/// Draws the application icon: a matrix of three by three colored pixels on a dark rounded square, with the one in the
/// center framed like in the pixel lens.
///
/// Run from the project root with `java tools/IconGenerator.java`. Every size is drawn on its own with Java2D, with the
/// cells on whole pixels.
public final class IconGenerator {

    private static final Path WINDOW_ICONS = Path.of("src/main/resources/name/ulbricht/pixelmatrix/icons");
    private static final Path WINDOWS_ICON = Path.of("src/packaging/windows/pixel-matrix.ico");
    private static final Path LINUX_ICON = Path.of("src/packaging/linux/pixel-matrix.png");
    private static final Path MACOS_ICON = Path.of("src/packaging/macos/pixel-matrix.icns");

    private static final int[] WINDOW_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    private static final int[] ICO_SIZES = {16, 20, 24, 32, 40, 48, 64, 256};
    private static final int[] ICNS_SIZES = {16, 32, 64, 128, 256, 512, 1024};
    private static final String[] ICNS_TYPES = {"icp4", "icp5", "icp6", "ic07", "ic08", "ic09", "ic10"};
    private static final int LINUX_SIZE = 256;

    private static final Color BACKGROUND = new Color(0x26282E);
    private static final Color CENTER = Color.WHITE;
    private static final Color FRAME = new Color(0xFF7A00);
    /// The colors of the corners; the cells between them are mixed.
    private static final Color TOP_LEFT = new Color(0x3F7FF0);
    private static final Color TOP_RIGHT = new Color(0xD64FB8);
    private static final Color BOTTOM_LEFT = new Color(0x1FBF9F);
    private static final Color BOTTOM_RIGHT = new Color(0xFFC23C);

    private IconGenerator() {
    }

    /// Writes all icon files; existing files are overwritten.
    ///
    /// @param args not used
    /// @throws IOException if a file cannot be written
    public static void main(final String[] args) throws IOException {
        for (final var size : WINDOW_SIZES) {
            writePng(WINDOW_ICONS.resolve("app-" + size + ".png"), size);
        }
        writeIco(WINDOWS_ICON, ICO_SIZES);
        writePng(LINUX_ICON, LINUX_SIZE);
        writeIcns(MACOS_ICON);
    }

    private static void draw(final Graphics2D g, final int size) {
        final var corner = size * 0.3;
        g.setColor(BACKGROUND);
        g.fill(new RoundRectangle2D.Double(0, 0, size, size, corner, corner));

        // all sizes are even, so even cells keep the matrix in the middle; what is left widens the gaps
        final var space = size * 0.88;
        var gap = (int) Math.max(1, Math.round(size * 0.06));
        final var cell = 2 * (int) ((space - 2 * gap) / 6);
        while (3 * cell + 2 * (gap + 1) <= space) {
            gap++;
        }
        final var start = (size - 3 * cell - 2 * gap) / 2;
        final var rounding = size < 48 ? 0 : cell * 0.25;
        for (var row = 0; row < 3; row++) {
            for (var column = 0; column < 3; column++) {
                final var center = row == 1 && column == 1;
                g.setColor(center ? CENTER : mix(mix(TOP_LEFT, TOP_RIGHT, column / 2.0),
                        mix(BOTTOM_LEFT, BOTTOM_RIGHT, column / 2.0), row / 2.0));
                g.fill(new RoundRectangle2D.Double(start + column * (cell + gap), start + row * (cell + gap), cell,
                        cell, rounding, rounding));
            }
        }
        // the frame lies on the outside of the center, in the gap; filled below it, so no corner stays dark
        final var line = Math.max(1, gap * 3 / 4);
        final var position = start + cell + gap - line / 2.0;
        g.setColor(FRAME);
        g.fill(new RoundRectangle2D.Double(position, position, cell + line, cell + line, rounding, rounding));
        final var inner = start + cell + gap;
        g.setColor(CENTER);
        g.fill(new RoundRectangle2D.Double(inner, inner, cell, cell, rounding * 0.6, rounding * 0.6));
        g.setColor(FRAME);
        g.setStroke(new BasicStroke((float) line, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.draw(new RoundRectangle2D.Double(position, position, cell + line, cell + line, rounding, rounding));
    }

    private static Color mix(final Color first, final Color second, final double share) {
        return new Color(mix(first.getRed(), second.getRed(), share), mix(first.getGreen(), second.getGreen(), share),
                mix(first.getBlue(), second.getBlue(), share));
    }

    private static int mix(final int first, final int second, final double share) {
        return (int) Math.round(first + (second - first) * share);
    }

    private static byte[] render(final int size) throws IOException {
        final var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final var g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        draw(g, size);
        g.dispose();
        final var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    private static void writePng(final Path file, final int size) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, render(size));
    }

    /// Writes a Windows icon whose entries are PNG images (supported since Windows Vista).
    private static void writeIco(final Path file, final int... sizes) throws IOException {
        final var pngs = new ArrayList<byte[]>();
        for (final var size : sizes) {
            pngs.add(render(size));
        }
        final var headerSize = 6 + 16 * sizes.length;
        final var total = headerSize + pngs.stream().mapToInt(png -> png.length).sum();
        final var buffer = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        var offset = headerSize;
        for (var i = 0; i < sizes.length; i++) {
            final var dimension = (byte) (sizes[i] >= 256 ? 0 : sizes[i]);
            buffer.put(dimension).put(dimension).put((byte) 0).put((byte) 0);
            buffer.putShort((short) 1).putShort((short) 32);
            buffer.putInt(pngs.get(i).length).putInt(offset);
            offset += pngs.get(i).length;
        }
        pngs.forEach(buffer::put);
        Files.createDirectories(file.getParent());
        Files.write(file, buffer.array());
    }

    /// Writes a macOS icon whose entries are PNG images.
    private static void writeIcns(final Path file) throws IOException {
        final var entries = new ByteArrayOutputStream();
        for (var i = 0; i < ICNS_SIZES.length; i++) {
            final var png = render(ICNS_SIZES[i]);
            entries.write(ICNS_TYPES[i].getBytes(StandardCharsets.US_ASCII));
            entries.write(ByteBuffer.allocate(4).putInt(8 + png.length).array());
            entries.write(png);
        }
        final var icns = new ByteArrayOutputStream();
        icns.write("icns".getBytes(StandardCharsets.US_ASCII));
        icns.write(ByteBuffer.allocate(4).putInt(8 + entries.size()).array());
        entries.writeTo(icns);
        Files.createDirectories(file.getParent());
        Files.write(file, icns.toByteArray());
    }
}
