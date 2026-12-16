package name.ulbricht.pixelmatrix.view;

import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Divisor;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.NumberText;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The view model of the editor for the selected step of the image in the front.
final class StepViewModel {

    /// What is being edited.
    enum Kind {
        NONE, CONVOLUTION, GRADIENT, COLOR
    }

    /// The fields of a matrix, row by row. A color matrix has its offsets in a fourth column.
    record Fields(int columns, List<NumberInput> inputs) {
    }

    private final ObservableValue<ImageViewModel> image;
    private final NumberText format = new NumberText(Locale.getDefault(Locale.Category.FORMAT));
    private final ReadOnlyObjectWrapper<Kind> kind = new ReadOnlyObjectWrapper<>(this, "kind", Kind.NONE);
    private final ReadOnlyObjectWrapper<Fields> fields =
            new ReadOnlyObjectWrapper<>(this, "fields", new Fields(0, List.of()));
    private final BooleanProperty verticalShown = new SimpleBooleanProperty(this, "verticalShown");
    private final ObjectProperty<Integer> size = new SimpleObjectProperty<>(this, "size", 3);
    private final BooleanProperty automaticDivisor = new SimpleBooleanProperty(this, "automaticDivisor");
    private final ObjectProperty<EdgeMode> edge = new SimpleObjectProperty<>(this, "edge", EdgeMode.REPEAT);
    private final DoubleProperty strength = new SimpleDoubleProperty(this, "strength", 1);
    private final NumberInput divisor = new NumberInput(this.format,
            value -> change(step -> withDivisor(step, value), "divisor"));
    private final NumberInput offset = new NumberInput(this.format,
            value -> change(step -> withOffset(step, value), "offset"));
    private boolean updating;
    private boolean changing;

    StepViewModel(final ObservableValue<ImageViewModel> image) {
        this.image = image;
        image.subscribe(_ -> show(true));
        this.verticalShown.subscribe(_ -> show(true));
        // invalid input belongs to a step, so it stays only while the editor itself changes this step
        image.flatMap(ImageViewModel::chainProperty).subscribe(_ -> show(!this.changing));

        this.size.subscribe(value -> select(step -> withSize(step, value)));
        this.automaticDivisor.subscribe(value -> select(step -> withAutomaticDivisor(step, value)));
        this.edge.subscribe(value -> select(step -> withEdge(step, value)));
        this.strength.subscribe(value -> change(step -> step.withStrength(value.doubleValue()), "strength"));
    }

    /// Changes the selected step after a selection; one that cannot be used is taken back.
    private void select(final UnaryOperator<Step> change) {
        if (!change(change, null)) {
            show(false);
        }
    }

    /// Changes the selected step.
    ///
    /// @param change creates the new step; throws an `IllegalArgumentException` if a number cannot be used
    /// @param value  identifies the changed value, so that quick changes of it are undone together, or `null`
    /// @return whether the value can be used
    private boolean change(final UnaryOperator<Step> change, final Object value) {
        if (this.updating || this.kind.get() == Kind.NONE) {
            return true;
        }
        final var current = this.image.getValue();
        this.changing = true;
        try {
            current.changeSelectedStep(change.apply(current.getChain().selectedStep().orElseThrow()), value);
            return true;
        } catch (IllegalArgumentException _) {
            return false;
        } finally {
            this.changing = false;
        }
    }

    /// Shows the selected step.
    ///
    /// @param fresh whether texts are replaced even if their numbers are still the same
    private void show(final boolean fresh) {
        final var state = this.image.getValue() == null ? ChainState.EMPTY : this.image.getValue().getChain();
        this.updating = true;
        switch (state.selectedStep().orElse(null)) {
            case null -> {
                this.kind.set(Kind.NONE);
                showNumbers(fresh, 0);
            }
            case final Convolution convolution -> {
                this.kind.set(Kind.CONVOLUTION);
                showMatrix(fresh, convolution.matrix());
                final var automatic = convolution.divisor().fixed().isEmpty();
                this.automaticDivisor.set(automatic);
                // the user cannot correct invalid input while the divisor is automatic
                showNumber(this.divisor, fresh || automatic, convolution.divisor().valueFor(convolution.matrix()));
                showNumber(this.offset, fresh, convolution.offset());
                this.edge.set(convolution.edge());
                this.strength.set(convolution.strength());
            }
            case final Gradient gradient -> {
                this.kind.set(Kind.GRADIENT);
                showMatrix(fresh, this.verticalShown.get() ? gradient.vertical() : gradient.horizontal());
                this.automaticDivisor.set(false);
                showNumber(this.divisor, fresh, gradient.divisor());
                this.edge.set(gradient.edge());
                this.strength.set(gradient.strength());
            }
            case final ColorTransform color -> {
                this.kind.set(Kind.COLOR);
                showNumbers(fresh, 4, toArray(color));
                this.strength.set(color.strength());
            }
        }
        this.updating = false;
    }

    private static void showNumber(final NumberInput input, final boolean fresh, final double value) {
        if (fresh) {
            input.reset(value);
        } else {
            input.update(value);
        }
    }

    private void showMatrix(final boolean fresh, final Matrix matrix) {
        this.size.set(matrix.size());
        showNumbers(fresh, matrix.size(), matrix.toArray());
    }

    private void showNumbers(final boolean fresh, final int columns, final double... values) {
        final var old = this.fields.get();
        final var fitting = old.columns() == columns && old.inputs().size() == values.length;
        final var shown = fitting ? old : new Fields(columns,
                IntStream.range(0, values.length).mapToObj(this::createInput).toList());
        for (var i = 0; i < values.length; i++) {
            showNumber(shown.inputs().get(i), fresh, values[i]);
        }
        this.fields.set(shown);
    }

    private NumberInput createInput(final int index) {
        return new NumberInput(this.format, value -> change(step -> withNumber(step, index, value),
                List.of(this.verticalShown.get(), index)));
    }

    /// The rows of the matrix with their offsets.
    private static double[] toArray(final ColorTransform color) {
        final var offsets = new double[] {color.redOffset(), color.greenOffset(), color.blueOffset()};
        final var values = new double[12];
        for (var i = 0; i < values.length; i++) {
            values[i] = i % 4 == 3 ? offsets[i / 4] : color.matrix().value(i / 4, i % 4);
        }
        return values;
    }

    private Step withNumber(final Step step, final int index, final double value) {
        return switch (step) {
            case final Convolution old -> new Convolution(with(old.matrix(), index, value), old.divisor(),
                    old.offset(), old.edge(), old.strength(), old.enabled());
            case final Gradient old -> new Gradient(
                    this.verticalShown.get() ? old.horizontal() : with(old.horizontal(), index, value),
                    this.verticalShown.get() ? with(old.vertical(), index, value) : old.vertical(),
                    old.divisor(), old.edge(), old.strength(), old.enabled());
            case final ColorTransform old -> {
                final var v = toArray(old);
                v[index] = value;
                yield new ColorTransform(Matrix.of(v[0], v[1], v[2], v[4], v[5], v[6], v[8], v[9], v[10]),
                        v[3], v[7], v[11], old.strength(), old.enabled());
            }
        };
    }

    private static Matrix with(final Matrix matrix, final int index, final double value) {
        return matrix.with(index / matrix.size(), index % matrix.size(), value);
    }

    private static Step withSize(final Step step, final int size) {
        return switch (step) {
            case final Convolution old -> new Convolution(old.matrix().resized(size), old.divisor(), old.offset(),
                    old.edge(), old.strength(), old.enabled());
            case final Gradient old -> new Gradient(old.horizontal().resized(size), old.vertical().resized(size),
                    old.divisor(), old.edge(), old.strength(), old.enabled());
            case final ColorTransform old -> old;
        };
    }

    private static Step withDivisor(final Step step, final double value) {
        return switch (step) {
            case final Convolution old -> withDivisor(old, Divisor.of(value));
            case final Gradient old -> new Gradient(old.horizontal(), old.vertical(), value, old.edge(),
                    old.strength(), old.enabled());
            case final ColorTransform old -> old;
        };
    }

    private static Step withAutomaticDivisor(final Step step, final boolean automatic) {
        return step instanceof final Convolution old
                ? withDivisor(old, automatic ? Divisor.AUTOMATIC : Divisor.of(old.divisor().valueFor(old.matrix())))
                : step;
    }

    private static Convolution withDivisor(final Convolution old, final Divisor divisor) {
        return new Convolution(old.matrix(), divisor, old.offset(), old.edge(), old.strength(), old.enabled());
    }

    private static Step withOffset(final Step step, final double offset) {
        return step instanceof final Convolution old
                ? new Convolution(old.matrix(), old.divisor(), offset, old.edge(), old.strength(), old.enabled())
                : step;
    }

    private static Step withEdge(final Step step, final EdgeMode edge) {
        return switch (step) {
            case final Convolution old -> new Convolution(old.matrix(), old.divisor(), old.offset(), edge,
                    old.strength(), old.enabled());
            case final Gradient old -> new Gradient(old.horizontal(), old.vertical(), old.divisor(), edge,
                    old.strength(), old.enabled());
            case final ColorTransform old -> old;
        };
    }

    ReadOnlyObjectProperty<Kind> kindProperty() {
        return this.kind.getReadOnlyProperty();
    }

    /// The fields of the shown matrix; new ones if its size changes.
    ReadOnlyObjectProperty<Fields> fieldsProperty() {
        return this.fields.getReadOnlyProperty();
    }

    /// Whether the vertical matrix of a gradient is shown instead of the horizontal one.
    BooleanProperty verticalShownProperty() {
        return this.verticalShown;
    }

    ObjectProperty<Integer> sizeProperty() {
        return this.size;
    }

    BooleanProperty automaticDivisorProperty() {
        return this.automaticDivisor;
    }

    NumberInput getDivisor() {
        return this.divisor;
    }

    NumberInput getOffset() {
        return this.offset;
    }

    ObjectProperty<EdgeMode> edgeProperty() {
        return this.edge;
    }

    DoubleProperty strengthProperty() {
        return this.strength;
    }

    ObservableValue<String> strengthText() {
        return this.strength.map(value -> Messages.format("step.strengthValue", value));
    }
}
