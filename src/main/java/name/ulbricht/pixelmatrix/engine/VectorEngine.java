package name.ulbricht.pixelmatrix.engine;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.IntVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

/// Calculates several columns at once with the Vector API.
///
/// The columns that do not fill a vector at the end of a row are left to the plain Java engine.
final class VectorEngine extends JavaEngine {

    private static final VectorSpecies<Float> FLOATS = FloatVector.SPECIES_PREFERRED;
    private static final VectorSpecies<Integer> INTS = FLOATS.withLanes(int.class);
    private static final int LANES = FLOATS.length();

    @Override
    void unpack(final int[] pixels, final int offset, final float[][] channels, final int shift, final int from,
            final int to) {
        var x = from;
        for (; x <= to - LANES; x += LANES) {
            final var pixel = IntVector.fromArray(INTS, pixels, offset + x);
            channel(pixel, 16).intoArray(channels[0], shift + x);
            channel(pixel, 8).intoArray(channels[1], shift + x);
            channel(pixel, 0).intoArray(channels[2], shift + x);
        }
        super.unpack(pixels, offset, channels, shift, x, to);
    }

    private static FloatVector channel(final IntVector pixel, final int shift) {
        final var value = pixel.lanewise(VectorOperators.LSHR, shift).and(0xFF);
        return (FloatVector) value.convertShape(VectorOperators.I2F, FLOATS, 0);
    }

    @Override
    void sumRow(final float[][] rows, final float[] weights, final float[] target, final int from, final int to) {
        final var size = rows.length;
        var x = from;
        for (; x <= to - LANES; x += LANES) {
            var sum = FloatVector.zero(FLOATS);
            for (var row = 0; row < size; row++) {
                final var values = rows[row];
                for (var column = 0; column < size; column++) {
                    sum = sum.add(FloatVector.fromArray(FLOATS, values, x + column).mul(weights[row * size + column]));
                }
            }
            sum.intoArray(target, x);
        }
        super.sumRow(rows, weights, target, x, to);
    }

    @Override
    void scaleRow(final float[] values, final float divisor, final float offset, final int from, final int to) {
        var x = from;
        for (; x <= to - LANES; x += LANES) {
            FloatVector.fromArray(FLOATS, values, x).div(divisor).add(offset).intoArray(values, x);
        }
        super.scaleRow(values, divisor, offset, x, to);
    }

    @Override
    void magnitudeRow(final float[] x, final float[] y, final float divisor, final int from, final int to) {
        var i = from;
        for (; i <= to - LANES; i += LANES) {
            final var first = FloatVector.fromArray(FLOATS, x, i);
            final var second = FloatVector.fromArray(FLOATS, y, i);
            first.mul(first).add(second.mul(second)).sqrt().div(divisor).intoArray(x, i);
        }
        super.magnitudeRow(x, y, divisor, i, to);
    }

    @Override
    void mixRow(final float[][] input, final float[] weights, final int index, final float offset,
            final float[] target, final int from, final int to) {
        var x = from;
        for (; x <= to - LANES; x += LANES) {
            FloatVector.fromArray(FLOATS, input[0], x).mul(weights[index])
                    .add(FloatVector.fromArray(FLOATS, input[1], x).mul(weights[index + 1]))
                    .add(FloatVector.fromArray(FLOATS, input[2], x).mul(weights[index + 2]))
                    .add(offset)
                    .intoArray(target, x);
        }
        super.mixRow(input, weights, index, offset, target, x, to);
    }

    @Override
    void pack(final int[] source, final int offset, final float[][] result, final float strength,
            final int[] target, final int from, final int to) {
        var x = from;
        for (; x <= to - LANES; x += LANES) {
            final var pixel = IntVector.fromArray(INTS, source, offset + x);
            pixel.and(0xFF000000)
                    .or(finish(result[0], x, channel(pixel, 16), strength).lanewise(VectorOperators.LSHL, 16))
                    .or(finish(result[1], x, channel(pixel, 8), strength).lanewise(VectorOperators.LSHL, 8))
                    .or(finish(result[2], x, channel(pixel, 0), strength))
                    .intoArray(target, offset + x);
        }
        super.pack(source, offset, result, strength, target, x, to);
    }

    private static IntVector finish(final float[] result, final int index, final FloatVector input,
            final float strength) {
        final var mixed = FloatVector.fromArray(FLOATS, result, index).max(0f).min(255f).mul(strength)
                .add(input.mul(1 - strength)).add(0.5f);
        return (IntVector) mixed.convertShape(VectorOperators.F2I, INTS, 0);
    }
}
