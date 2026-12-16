package name.ulbricht.pixelmatrix.engine;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;

/// Measures the complete calculation for an image of 24 megapixels; see `CLAUDE.md` for the command.
class EngineBenchmark {

    private static final int WIDTH = 6000;
    private static final int HEIGHT = 4000;
    private static final int WARM_UP_RUNS = 15;
    private static final int MEASURED_RUNS = 25;

    @ParameterizedTest
    @EnumSource
    @EnabledIfSystemProperty(named = "benchmark", matches = "true")
    void measureChains(final EngineType type) {
        final var image = PixelImage.wrap(WIDTH, HEIGHT, new Random(1).ints((long) WIDTH * HEIGHT).toArray());
        final var engine = type.create();
        chains().forEach((name, chain) -> {
            for (var run = 0; run < WARM_UP_RUNS; run++) {
                engine.apply(chain, image);
            }
            final var times = new long[MEASURED_RUNS];
            for (var run = 0; run < MEASURED_RUNS; run++) {
                final var begin = System.nanoTime();
                engine.apply(chain, image);
                times[run] = System.nanoTime() - begin;
            }
            Arrays.sort(times);
            System.out.printf("%-6s %-26s median %4.0f ms, maximum %4.0f ms%n", type, name,
                    times[MEASURED_RUNS / 2] / 1e6, times[MEASURED_RUNS - 1] / 1e6);
        });
    }

    private static Map<String, Chain> chains() {
        final var gaussian = new Convolution(Matrix.of(1, 2, 1, 2, 4, 2, 1, 2, 1));
        final var sobel = new Gradient(Matrix.of(-1, 0, 1, -2, 0, 2, -1, 0, 1),
                Matrix.of(-1, -2, -1, 0, 0, 0, 1, 2, 1));
        final var sepia = new ColorTransform(
                Matrix.of(0.393, 0.769, 0.189, 0.349, 0.686, 0.168, 0.272, 0.534, 0.131), 0, 0, 0);
        final var values = new double[49];
        Arrays.fill(values, 1);
        final var mean = new Convolution(Matrix.of(values));
        final var chains = new LinkedHashMap<String, Chain>();
        chains.put("sepia", new Chain(sepia));
        chains.put("gaussian 3x3", new Chain(gaussian));
        chains.put("mean 7x7", new Chain(mean));
        chains.put("gaussian, sobel, sepia", new Chain(gaussian, sobel, sepia));
        chains.put("three times mean 7x7", new Chain(mean, mean, mean));
        return chains;
    }
}
