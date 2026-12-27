package name.ulbricht.pixelmatrix.image;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;

import name.ulbricht.pixelmatrix.engine.PixelImage;

/// Images to start with, without a file. They are drawn when they are needed.
public enum SampleImage {

    /// Hills in front of the evening sky: soft gradients, fine texture and noise, like a photo.
    LANDSCAPE {

        @Override
        void paint(final Graphics2D graphics) {
            graphics.setPaint(new GradientPaint(0, 0, new Color(0x2B4C8C), 0, 520, new Color(0xF6B26B)));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            for (var radius = 160; radius > 60; radius -= 4) {
                graphics.setColor(new Color(255, 236, 170, 10));
                graphics.fill(circle(820, 330, radius));
            }
            graphics.setColor(new Color(0xFFF3C4));
            graphics.fill(circle(820, 330, 60));
            final var random = new Random(7);
            hill(graphics, random, 470, 60, new Color(0x7A6C93));
            hill(graphics, random, 550, 45, new Color(0x4C5B7A));
            hill(graphics, random, 630, 30, new Color(0x2F5D50));
            for (var i = 0; i < 90; i++) {
                final var x = random.nextInt(WIDTH);
                tree(graphics, x, 660 + random.nextInt(130), 18 + random.nextInt(40), random);
            }
        }

        private void hill(final Graphics2D graphics, final Random random, final int top, final int height,
                final Color color) {
            final var phase = random.nextDouble(7);
            final var path = new Path2D.Double();
            path.moveTo(0, HEIGHT);
            for (var x = 0; x <= WIDTH; x += 4) {
                final var wave = Math.sin(x / 170.0 + phase) + Math.sin(x / 47.0 + 2 * phase) / 3;
                path.lineTo(x, top - height * wave);
            }
            path.lineTo(WIDTH, HEIGHT);
            graphics.setPaint(new GradientPaint(0, top - height, color, 0, HEIGHT, color.darker().darker()));
            graphics.fill(path);
        }

        private void tree(final Graphics2D graphics, final int x, final int y, final int size, final Random random) {
            graphics.setColor(new Color(20 + random.nextInt(25), 60 + random.nextInt(50), 40 + random.nextInt(20)));
            for (var i = 0; i < 3; i++) {
                final var path = new Path2D.Double();
                final var bottom = y - i * size / 2.0;
                path.moveTo(x - size / (2.0 + i), bottom);
                path.lineTo(x, bottom - size);
                path.lineTo(x + size / (2.0 + i), bottom);
                graphics.fill(path);
            }
        }

        @Override
        int noise() {
            return 9;
        }
    },

    /// Hard edges, thin lines and flat colors, partly transparent.
    SHAPES {

        @Override
        void paint(final Graphics2D graphics) {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, WIDTH, HEIGHT / 2);
            final var colors = new Color[] {new Color(0xD7263D), new Color(0xF46036), new Color(0xFFD23F),
                new Color(0x1B998B), new Color(0x2E86AB), new Color(0x5F4BB6)};
            for (var i = 0; i < colors.length; i++) {
                final var left = 40 + i * 196;
                final var center = left + 70;
                final var right = left + 140;
                graphics.setColor(colors[i]);
                graphics.fill(circle(center, 120, 80));
                graphics.fillRect(left, 440, 140, 140);
                graphics.setColor(Color.BLACK);
                graphics.setStroke(new BasicStroke(i + 1));
                graphics.draw(circle(center, 300, 70));
                graphics.drawLine(left, 370, right, 230);
            }
            for (var i = 0; i < 60; i++) {
                graphics.setColor(new Color(0, 0, 0, 255 - 4 * i));
                graphics.fillRect(40 + i * 19, 640, 2 + i / 6, 110);
            }
        }
    },

    /// All hues with all brightnesses, above a gray scale.
    COLORS {

        @Override
        void paint(final Graphics2D graphics) {
            for (var x = 0; x < WIDTH; x++) {
                for (var y = 0; y < 640; y++) {
                    final var position = y / 320f;
                    graphics.setColor(Color.getHSBColor((float) x / WIDTH, Math.min(1, position),
                            Math.min(1, 2 - position)));
                    graphics.fillRect(x, y, 1, 1);
                }
                graphics.setColor(new Color(0x010101 * (x * 256 / WIDTH)));
                graphics.fillRect(x, 640, 1, 80);
                graphics.setColor(new Color(0x010101 * (x * 12 / WIDTH * 255 / 11)));
                graphics.fillRect(x, 720, 1, 80);
            }
        }
    };

    private static final int WIDTH = 1200;
    private static final int HEIGHT = 800;

    /// {@return a new copy of the image}
    public PixelImage create() {
        final var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        final var graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            paint(graphics);
        } finally {
            graphics.dispose();
        }
        addNoise(image);
        return ImageFiles.convert(image);
    }

    private void addNoise(final BufferedImage image) {
        if (noise() > 0) {
            final var random = new Random(1);
            for (var y = 0; y < HEIGHT; y++) {
                for (var x = 0; x < WIDTH; x++) {
                    final var color = image.getRGB(x, y);
                    final var change = (int) (random.nextGaussian() * noise() / 2);
                    image.setRGB(x, y, color & 0xFF000000 | changed(color >> 16, change) << 16
                            | changed(color >> 8, change) << 8 | changed(color, change));
                }
            }
        }
    }

    private static int changed(final int value, final int change) {
        return Math.clamp((value & 0xFF) + change, 0, 255);
    }

    private static Ellipse2D circle(final double x, final double y, final double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    abstract void paint(Graphics2D graphics);

    /// The strength of the noise.
    int noise() {
        return 0;
    }
}
