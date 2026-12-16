package name.ulbricht.pixelmatrix.view;

import java.util.function.UnaryOperator;

import javafx.beans.binding.BooleanExpression;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The view model of the list of steps of the image in the front.
final class ChainViewModel {

    private final ObservableValue<ImageViewModel> image;
    private final ObservableList<Row> rows = FXCollections.observableArrayList();
    private final ObservableList<Row> readOnlyRows = FXCollections.unmodifiableObservableList(this.rows);
    private final ReadOnlyIntegerWrapper selected = new ReadOnlyIntegerWrapper(this, "selected", -1);
    private final ReadOnlyIntegerWrapper last = new ReadOnlyIntegerWrapper(this, "last", -1);
    private boolean updating;

    /// A row of the list. It stands for a position in the chain, not for a certain step.
    static final class Row {

        private final ObjectProperty<Step> step = new SimpleObjectProperty<>(this, "step");

        /// Whether the step at this position is switched on.
        ObservableValue<Boolean> enabled() {
            return this.step.map(Step::enabled);
        }

        /// The name of the step for the user.
        ObservableValue<String> text() {
            return this.step.map(Row::describe);
        }

        private static String describe(final Step step) {
            return switch (step) {
                case final Convolution convolution -> Messages.format("step.convolution", convolution.matrix().size());
                case final Gradient gradient -> Messages.format("step.gradient", gradient.horizontal().size());
                case ColorTransform _ -> Messages.format("step.color");
            };
        }
    }

    ChainViewModel(final ObservableValue<ImageViewModel> image) {
        this.image = image;
        image.flatMap(ImageViewModel::chainProperty).orElse(ChainState.EMPTY).subscribe(this::show);
    }

    private void show(final ChainState state) {
        final var steps = state.chain().steps();
        this.updating = true;
        if (this.rows.size() != steps.size()) {
            // a list control changes its selection on its own when rows come and go
            this.selected.set(-1);
        }
        while (this.rows.size() > steps.size()) {
            this.rows.removeLast();
        }
        for (var i = 0; i < steps.size(); i++) {
            if (i < this.rows.size()) {
                this.rows.get(i).step.set(steps.get(i));
            } else {
                final var row = new Row();
                row.step.set(steps.get(i));
                this.rows.add(row);
            }
        }
        this.last.set(steps.size() - 1);
        this.selected.set(state.selected());
        this.updating = false;
    }

    /// One row per step, unmodifiable.
    ObservableList<Row> getRows() {
        return this.readOnlyRows;
    }

    /// The position of the selected step, or -1.
    ReadOnlyIntegerProperty selectedProperty() {
        return this.selected.getReadOnlyProperty();
    }

    BooleanExpression canAdd() {
        return BooleanExpression.booleanExpression(this.image.map(_ -> true).orElse(false));
    }

    BooleanExpression canEdit() {
        return this.selected.greaterThanOrEqualTo(0);
    }

    BooleanExpression canMoveUp() {
        return this.selected.greaterThan(0);
    }

    BooleanExpression canMoveDown() {
        return this.selected.lessThan(this.last);
    }

    void select(final int index) {
        if (!this.updating && index >= 0) {
            this.image.getValue().selectStep(index);
        }
    }

    void setEnabled(final int index, final boolean enabled) {
        change(state -> new ChainState(
                state.chain().with(index, state.chain().steps().get(index).withEnabled(enabled)), index));
    }

    /// Adds a convolution that changes nothing yet.
    void addConvolution() {
        add(new Chain(new Convolution(Matrix.center(3))));
    }

    /// Adds a gradient with the Sobel matrices, as there is no gradient that changes nothing.
    void addGradient() {
        add(new Chain(new Gradient(Matrix.of(-1, 0, 1, -2, 0, 2, -1, 0, 1), Matrix.of(-1, -2, -1, 0, 0, 0, 1, 2, 1))));
    }

    /// Adds a color step that changes nothing yet.
    void addColor() {
        add(new Chain(new ColorTransform(Matrix.of(1, 0, 0, 0, 1, 0, 0, 0, 1), 0, 0, 0)));
    }

    /// Adds steps below the selected one.
    void add(final Chain steps) {
        insert(this.selected.get() + 1, steps);
    }

    /// Adds steps and selects the last one of them.
    ///
    /// @param index the position of the first one; limited to the length of the chain
    /// @param steps the steps
    void insert(final int index, final Chain steps) {
        change(state -> {
            final var position = Math.min(index, state.chain().steps().size());
            return new ChainState(state.chain().inserted(position, steps), position + steps.steps().size() - 1);
        });
    }

    void duplicate() {
        if (canEdit().get()) {
            change(state -> new ChainState(
                    state.chain().inserted(state.selected() + 1, state.chain().steps().get(state.selected())),
                    state.selected() + 1));
        }
    }

    void remove() {
        if (canEdit().get()) {
            change(state -> new ChainState(state.chain().removed(state.selected()), state.selected()));
        }
    }

    void moveUp() {
        if (canMoveUp().get()) {
            move(-1);
        }
    }

    void moveDown() {
        if (canMoveDown().get()) {
            move(1);
        }
    }

    private void move(final int distance) {
        change(state -> new ChainState(
                state.chain().moved(state.selected(), state.selected() + distance), state.selected() + distance));
    }

    private void change(final UnaryOperator<ChainState> change) {
        final var current = this.image.getValue();
        if (current != null) {
            current.changeChain(change.apply(current.getChain()));
        }
    }
}
