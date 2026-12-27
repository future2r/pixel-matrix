package name.ulbricht.pixelmatrix.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.PixelTrace;
import name.ulbricht.pixelmatrix.engine.PixelTrace.Sample;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.NumberText;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The view model of the pixel lens, which explains how the selected step calculates one pixel.
final class LensViewModel {

    /// A color channel.
    enum Channel {
        RED, GREEN, BLUE
    }

    /// One neighbor of the pixel.
    ///
    /// @param argb   its color
    /// @param value  its value in the selected channel
    /// @param weight its number in the matrix; two numbers for a gradient
    record Cell(int argb, String value, String weight) {
    }

    /// What the lens shows.
    ///
    /// @param title   the position of the pixel, or a hint if there is none
    /// @param columns the number of columns of the cells
    /// @param cells   the neighbors row by row; empty for a color step
    /// @param lines   the calculation
    record Content(String title, int columns, List<Cell> cells, List<String> lines) {

        static Content hint(final String text) {
            return new Content(text, 0, List.of(), List.of());
        }
    }

    private static final int MAX_WEIGHT_LENGTH = 5;

    private final NumberText format = new NumberText(Locale.getDefault(Locale.Category.FORMAT));
    private final ObservableValue<ImageViewModel> image;
    private final ObjectProperty<Channel> channel = new SimpleObjectProperty<>(this, "channel", Channel.RED);
    private final ReadOnlyObjectWrapper<Content> content = new ReadOnlyObjectWrapper<>(this, "content");

    LensViewModel(final ObservableValue<ImageViewModel> image) {
        this.image = image;
        image.flatMap(ImageViewModel::lensPixelProperty).subscribe(_ -> update());
        image.flatMap(ImageViewModel::calculationProperty).subscribe(_ -> update());
        this.channel.subscribe(_ -> update());
    }

    /// The channel of the shown values.
    ObjectProperty<Channel> channelProperty() {
        return this.channel;
    }

    ReadOnlyObjectProperty<Content> contentProperty() {
        return this.content.getReadOnlyProperty();
    }

    private void update() {
        final var current = this.image.getValue();
        final var calculation = current == null ? null : current.calculationProperty().get();
        if (calculation == null || calculation.chain().steps().isEmpty()) {
            this.content.set(Content.hint(Messages.format("lens.noStep")));
        } else if (current.lensPixelProperty().get() == null) {
            this.content.set(Content.hint(Messages.format("lens.noPixel")));
        } else {
            this.content.set(explain(calculation, current.lensPixelProperty().get()));
        }
    }

    private Content explain(final Calculation calculation, final Pixel pixel) {
        final var step = calculation.chain().steps().get(calculation.selected());
        final var traces = IntStream.range(0, 3)
                .mapToObj(i -> PixelTrace.of(step, calculation.input(), pixel.x(), pixel.y(), i)).toList();
        final var trace = traces.get(this.channel.get().ordinal());
        final var cells = switch (step) {
            case Convolution _ -> cells(trace, sample -> weight(sample.weight()));
            case Gradient _ -> cells(trace, sample -> weight(sample.weight()) + " | " + weight(sample.secondWeight()));
            case ColorTransform _ -> List.<Cell>of();
        };
        final var lines = new ArrayList<String>();
        switch (step) {
            case Convolution _ -> {
                lines.add(Messages.format("lens.convolution", rounded(trace.sum()), rounded(trace.divisor()),
                        signed(trace.offset()), rounded(trace.value())));
                lines.add(finish(step, trace));
            }
            case Gradient _ -> {
                lines.add(Messages.format("lens.sums", rounded(trace.sum()), rounded(trace.secondSum())));
                lines.add(Messages.format("lens.gradient", rounded(trace.divisor()), rounded(trace.value())));
                lines.add(finish(step, trace));
            }
            case ColorTransform _ -> {
                for (final var each : Channel.values()) {
                    lines.add(explainColor(each, traces.get(each.ordinal())));
                    lines.add(finish(step, traces.get(each.ordinal())));
                }
            }
        }
        if (!step.enabled()) {
            lines.add(Messages.format("lens.disabled"));
        }
        return new Content(Messages.format("status.position", pixel.x(), pixel.y()),
                (int) Math.sqrt(cells.size()), cells, List.copyOf(lines));
    }

    private static List<Cell> cells(final PixelTrace trace, final Function<Sample, String> weightText) {
        return trace.samples().stream()
                .map(sample -> new Cell(sample.argb(), Integer.toString(sample.value()), weightText.apply(sample)))
                .toList();
    }

    private String explainColor(final Channel target, final PixelTrace trace) {
        final var products = trace.samples().stream()
                .map(sample -> weight(sample.weight()) + " × " + sample.value())
                .collect(Collectors.joining(" + "));
        return Messages.format("lens.color", Messages.format("channel." + target), products,
                signed(trace.offset()), rounded(trace.value()));
    }

    private static String finish(final Step step, final PixelTrace trace) {
        return step.strength() == 1 ? Messages.format("lens.result", trace.result())
                : Messages.format("lens.mixed", step.strength(), trace.input(), trace.result());
    }

    private String weight(final double value) {
        final var exact = this.format.format(value);
        return exact.length() <= MAX_WEIGHT_LENGTH ? exact : rounded(value);
    }

    private String rounded(final double value) {
        return this.format.formatRounded(value, 2);
    }

    private String signed(final double value) {
        return (value < 0 ? "- " : "+ ") + rounded(Math.abs(value));
    }
}
