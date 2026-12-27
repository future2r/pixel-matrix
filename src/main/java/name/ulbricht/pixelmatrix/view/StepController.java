package name.ulbricht.pixelmatrix.view;

import javafx.beans.binding.BooleanExpression;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.GridPane;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.view.StepViewModel.Fields;
import name.ulbricht.pixelmatrix.view.StepViewModel.Kind;

/// Binds the editor of a step to the [StepViewModel].
final class StepController {

    /// The target of a key that does not leave the field.
    private static final int SAME_FIELD = -1;

    private final StepViewModel viewModel;

    @FXML
    private Node rootPane;
    @FXML
    private ComboBox<Integer> sizeBox;
    @FXML
    private Node directionRow;
    @FXML
    private RadioButton verticalButton;
    @FXML
    private GridPane matrixGrid;
    /// The names of the channels above and beside a color matrix.
    @FXML
    private ObservableList<Node> channelLabels;
    @FXML
    private Node divisorRow;
    @FXML
    private NumberField divisorField;
    @FXML
    private CheckBox automaticBox;
    @FXML
    private Node offsetRow;
    @FXML
    private NumberField offsetField;
    @FXML
    private Node edgeRow;
    @FXML
    private ComboBox<EdgeMode> edgeBox;
    @FXML
    private Slider strengthSlider;
    @FXML
    private Label strengthLabel;

    StepController(final StepViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        showControlsOfKind();
        bindControls();
    }

    private void showControlsOfKind() {
        final var kind = this.viewModel.kindProperty();
        final var convolution = kind.isEqualTo(Kind.CONVOLUTION);
        final var gradient = kind.isEqualTo(Kind.GRADIENT);
        showIf(this.rootPane, kind.isNotEqualTo(Kind.NONE));
        showIf(this.sizeBox, convolution.or(gradient));
        showIf(this.directionRow, gradient);
        showIf(this.divisorRow, convolution.or(gradient));
        showIf(this.automaticBox, convolution);
        showIf(this.offsetRow, convolution);
        showIf(this.edgeRow, convolution.or(gradient));
    }

    private void bindControls() {
        this.sizeBox.getItems().setAll(3, 5, 7);
        this.sizeBox.setConverter(new ValueConverter<>(size -> Messages.format("step.sizeValue", size)));
        this.sizeBox.valueProperty().bindBidirectional(this.viewModel.sizeProperty());
        this.verticalButton.selectedProperty().subscribe(this.viewModel.verticalShownProperty()::set);
        this.viewModel.fieldsProperty().subscribe(this::showFields);
        this.divisorField.setInput(this.viewModel.getDivisor());
        this.divisorField.disableProperty().bind(this.viewModel.automaticDivisorProperty());
        this.automaticBox.selectedProperty().bindBidirectional(this.viewModel.automaticDivisorProperty());
        this.offsetField.setInput(this.viewModel.getOffset());
        this.edgeBox.getItems().setAll(EdgeMode.values());
        this.edgeBox.setConverter(new ValueConverter<>(edge -> Messages.format("step.edge." + edge)));
        this.edgeBox.valueProperty().bindBidirectional(this.viewModel.edgeProperty());
        this.strengthSlider.valueProperty().bindBidirectional(this.viewModel.strengthProperty());
        this.strengthLabel.textProperty().bind(this.viewModel.strengthText());
    }

    @FXML
    private void handleAutomatic() {
        // a selection taken back at once does not reach the box through the binding
        this.automaticBox.setSelected(this.viewModel.automaticDivisorProperty().get());
    }

    private static void showIf(final Node node, final BooleanExpression condition) {
        node.visibleProperty().bind(condition);
        node.managedProperty().bind(condition);
    }

    private void showFields(final Fields fields) {
        this.matrixGrid.getChildren().clear();
        final var color = this.viewModel.kindProperty().get() == Kind.COLOR;
        final var shift = color ? 1 : 0;
        if (color) {
            this.matrixGrid.getChildren().addAll(this.channelLabels);
        }
        for (var i = 0; i < fields.inputs().size(); i++) {
            final var index = i;
            final var field = new NumberField();
            field.setInput(fields.inputs().get(i));
            field.addEventFilter(KeyEvent.KEY_PRESSED, event -> moveFocus(event, field, index, fields.columns()));
            this.matrixGrid.add(field, i % fields.columns() + shift, i / fields.columns() + shift);
        }
    }

    /// Moves between the fields with the arrow keys; left and right only from the end of the text.
    private void moveFocus(final KeyEvent event, final NumberField field, final int index, final int columns) {
        final var withModifier = event.isShiftDown() || event.isShortcutDown() || event.isAltDown();
        final var canLeaveText = !withModifier && field.getSelection().getLength() == 0;
        final var leavesAtStart = canLeaveText && field.getCaretPosition() == 0;
        final var leavesAtEnd = canLeaveText && field.getCaretPosition() == field.getLength();
        final var column = index % columns;
        final var target = switch (event.getCode()) {
            case UP -> index - columns;
            case DOWN -> index + columns;
            case LEFT -> leavesAtStart && column > 0 ? index - 1 : SAME_FIELD;
            case RIGHT -> leavesAtEnd && column < columns - 1 ? index + 1 : SAME_FIELD;
            default -> SAME_FIELD;
        };
        final var fields = this.matrixGrid.getChildren().stream().filter(NumberField.class::isInstance).toList();
        if (target >= 0 && target < fields.size()) {
            fields.get(target).requestFocus();
            event.consume();
        }
    }
}
