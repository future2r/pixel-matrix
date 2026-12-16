package name.ulbricht.pixelmatrix.engine;

import java.time.Duration;

import name.ulbricht.pixelmatrix.matrix.Chain;

/// The result of a chain for an image, together with what went into it.
///
/// @param source   the image the chain was applied to
/// @param chain    the chain
/// @param selected the position of the step whose input is kept; ignored for an empty chain
/// @param type     the engine that calculated
/// @param input    the image the selected step starts with: the result of the steps above it
/// @param output   the result of the whole chain
/// @param time     the time the last calculation of the output took
public record Calculation(PixelImage source, Chain chain, int selected, EngineType type, PixelImage input,
                          PixelImage output, Duration time) {

    /// Applies a chain to an image. Steps whose result is known from the previous calculation are not repeated.
    ///
    /// @param source   the image
    /// @param chain    the chain
    /// @param selected the position of the step whose input is kept; ignored for an empty chain
    /// @param type     the engine to use
    /// @param previous the previous calculation for the same image, or `null`
    /// @return the calculation
    public static Calculation run(final PixelImage source, final Chain chain, final int selected,
            final EngineType type, final Calculation previous) {
        final var start = System.nanoTime();
        final var engine = type.create();
        final var reusable = previous != null && previous.source == source && previous.type == type
                && selected >= previous.selected && previous.startsLike(chain);
        final var first = reusable ? previous.selected : 0;
        final var sameChain = previous != null && previous.source == source && previous.type == type
                && previous.chain.equals(chain);

        var image = reusable ? previous.input : source;
        var input = image;
        for (var i = first; i < chain.steps().size(); i++) {
            if (i == selected) {
                input = image;
                if (sameChain) {
                    // only another step was selected
                    return new Calculation(source, chain, selected, type, input, previous.output, previous.time);
                }
            }
            if (chain.steps().get(i).enabled()) {
                image = engine.apply(chain.steps().get(i), image);
            }
        }
        return new Calculation(source, chain, selected, type, input, image,
                Duration.ofNanos(System.nanoTime() - start));
    }

    /// Whether the steps above the selected one are the same in another chain.
    private boolean startsLike(final Chain other) {
        return this.selected >= 0 && this.selected <= Math.min(this.chain.steps().size(), other.steps().size())
                && this.chain.steps().subList(0, this.selected).equals(other.steps().subList(0, this.selected));
    }
}
