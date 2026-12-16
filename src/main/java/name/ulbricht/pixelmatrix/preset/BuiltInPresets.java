package name.ulbricht.pixelmatrix.preset;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.Step;
import name.ulbricht.pixelmatrix.preset.Preset.Group;

/// The presets that are part of the application.
public final class BuiltInPresets {

    private static final double[] LUMINANCE = {0.299, 0.587, 0.114};

    private BuiltInPresets() {
    }

    /// {@return all built-in presets, ordered by their groups, with names in the default locale}
    public static List<Preset> all() {
        return List.of(
                preset("identity", Group.CONVOLUTION, new Convolution(Matrix.center(3))),
                preset("mean3", Group.CONVOLUTION, separable(1, 1, 1)),
                preset("mean5", Group.CONVOLUTION, separable(1, 1, 1, 1, 1)),
                preset("mean7", Group.CONVOLUTION, separable(1, 1, 1, 1, 1, 1, 1)),
                preset("gaussian3", Group.CONVOLUTION, gaussian3()),
                preset("gaussian5", Group.CONVOLUTION, separable(1, 4, 6, 4, 1)),
                preset("gaussian7", Group.CONVOLUTION, separable(1, 6, 15, 20, 15, 6, 1)),
                preset("sharpen", Group.CONVOLUTION, convolution(0, -1, 0, -1, 5, -1, 0, -1, 0)),
                preset("strongSharpen", Group.CONVOLUTION, strongSharpen()),
                preset("unsharpMask", Group.CONVOLUTION, convolution(
                        -1, -4, -6, -4, -1,
                        -4, -16, -24, -16, -4,
                        -6, -24, 476, -24, -6,
                        -4, -16, -24, -16, -4,
                        -1, -4, -6, -4, -1)),
                preset("emboss", Group.CONVOLUTION, convolution(-2, -1, 0, -1, 1, 1, 0, 1, 2)),
                preset("motionBlur", Group.CONVOLUTION, motionBlur()),

                preset("sobel", Group.EDGES, sobel()),
                preset("prewitt", Group.EDGES, new Gradient(
                        Matrix.of(-1, 0, 1, -1, 0, 1, -1, 0, 1), Matrix.of(-1, -1, -1, 0, 0, 0, 1, 1, 1))),
                preset("scharr", Group.EDGES, new Gradient(
                        Matrix.of(-3, 0, 3, -10, 0, 10, -3, 0, 3), Matrix.of(-3, -10, -3, 0, 0, 0, 3, 10, 3),
                        4, EdgeMode.REPEAT, 1, true)),
                preset("laplace4", Group.EDGES, convolution(0, -1, 0, -1, 4, -1, 0, -1, 0)),
                preset("laplace8", Group.EDGES, convolution(-1, -1, -1, -1, 8, -1, -1, -1, -1)),
                preset("laplacianOfGaussian", Group.EDGES, convolution(
                        0, 0, -1, 0, 0,
                        0, -1, -2, -1, 0,
                        -1, -2, 16, -2, -1,
                        0, -1, -2, -1, 0,
                        0, 0, -1, 0, 0)),

                preset("grayscale", Group.COLOR, grayscale()),
                preset("sepia", Group.COLOR, sepia()),
                preset("invert", Group.COLOR, invert()),
                preset("brightness", Group.COLOR, scaled(1, 1, 1, 40)),
                preset("contrast", Group.COLOR, scaled(1.5, 1.5, 1.5, -64)),
                preset("saturation", Group.COLOR, saturation(1.5)),
                preset("warm", Group.COLOR, scaled(1.12, 1.02, 0.85, 0)),
                preset("cool", Group.COLOR, scaled(0.85, 1, 1.15, 0)),
                preset("swapChannels", Group.COLOR, color(0, 0, 1, 0, 1, 0, 1, 0, 0)),
                preset("red", Group.COLOR, scaled(1, 0, 0, 0)),
                preset("green", Group.COLOR, scaled(0, 1, 0, 0)),
                preset("blue", Group.COLOR, scaled(0, 0, 1, 0)),

                preset("oldPhoto", Group.CHAINS, gaussian3(), sepia(), scaled(0.8, 0.8, 0.8, 35)),
                preset("pencil", Group.CHAINS, grayscale(), gaussian3(), sobel(), invert()),
                preset("comic", Group.CHAINS, strongSharpen().withStrength(0.5), saturation(1.8),
                        scaled(2, 2, 2, -128)));
    }

    private static Preset preset(final String key, final Group group, final Step... steps) {
        return new Preset(Messages.format("preset." + key), group, new Chain(steps), Optional.empty());
    }

    private static Convolution convolution(final double... values) {
        return new Convolution(Matrix.of(values));
    }

    /// The matrix whose values are the products of two weights: one of the row and one of the column.
    private static Convolution separable(final int... weights) {
        final var size = weights.length;
        final var values = new double[size * size];
        Arrays.setAll(values, i -> weights[i / size] * weights[i % size]);
        return convolution(values);
    }

    private static Convolution gaussian3() {
        return separable(1, 2, 1);
    }

    private static Convolution strongSharpen() {
        return convolution(-1, -1, -1, -1, 9, -1, -1, -1, -1);
    }

    private static Convolution motionBlur() {
        final var values = new double[49];
        // the diagonal
        Arrays.setAll(values, i -> i % 8 == 0 ? 1 : 0);
        return convolution(values);
    }

    /// {@return the gradient with the Sobel matrices}
    public static Gradient sobel() {
        return new Gradient(Matrix.of(-1, 0, 1, -2, 0, 2, -1, 0, 1), Matrix.of(-1, -2, -1, 0, 0, 0, 1, 2, 1));
    }

    private static ColorTransform color(final double... values) {
        return new ColorTransform(Matrix.of(values), 0, 0, 0);
    }

    private static ColorTransform grayscale() {
        return color(LUMINANCE[0], LUMINANCE[1], LUMINANCE[2], LUMINANCE[0], LUMINANCE[1], LUMINANCE[2],
                LUMINANCE[0], LUMINANCE[1], LUMINANCE[2]);
    }

    private static ColorTransform sepia() {
        return color(0.393, 0.769, 0.189, 0.349, 0.686, 0.168, 0.272, 0.534, 0.131);
    }

    private static ColorTransform invert() {
        return scaled(-1, -1, -1, 255);
    }

    private static ColorTransform scaled(final double red, final double green, final double blue,
            final double offset) {
        return new ColorTransform(Matrix.of(red, 0, 0, 0, green, 0, 0, 0, blue), offset, offset, offset);
    }

    /// Moves the channels away from the gray of the same brightness.
    private static ColorTransform saturation(final double factor) {
        final var values = new double[9];
        // short numbers for the fields of the editor
        Arrays.setAll(values, i -> Math.round(
                1000 * ((1 - factor) * LUMINANCE[i % 3] + (i % 4 == 0 ? factor : 0))) / 1000.0);
        return color(values);
    }
}
