package name.ulbricht.pixelmatrix.view;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Subscription;

import name.ulbricht.pixelmatrix.view.ChainViewModel.Row;

/// Binds the list of steps to the [ChainViewModel] and forwards the commands to it.
final class ChainController {

    private final ChainViewModel viewModel;

    @FXML
    private Node addButton;
    @FXML
    private ListView<Row> stepList;
    @FXML
    private Node upButton;
    @FXML
    private Node downButton;
    @FXML
    private Node duplicateButton;
    @FXML
    private Node removeButton;

    ChainController(final ChainViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        this.stepList.setCellFactory(_ -> new StepCell());
        this.stepList.setItems(this.viewModel.getRows());
        final var selection = this.stepList.getSelectionModel();
        this.viewModel.selectedProperty().subscribe(index -> selection.clearAndSelect(index.intValue()));
        selection.selectedIndexProperty().subscribe(index -> this.viewModel.select(index.intValue()));

        this.addButton.disableProperty().bind(this.viewModel.canAdd().not());
        this.upButton.disableProperty().bind(this.viewModel.canMoveUp().not());
        this.downButton.disableProperty().bind(this.viewModel.canMoveDown().not());
        this.duplicateButton.disableProperty().bind(this.viewModel.canEdit().not());
        this.removeButton.disableProperty().bind(this.viewModel.canEdit().not());
    }

    /// A step with its switch.
    private final class StepCell extends ListCell<Row> {

        private final CheckBox enabledBox = new CheckBox();
        private Subscription subscription = Subscription.EMPTY;

        StepCell() {
            this.enabledBox.setFocusTraversable(false);
            this.enabledBox.setOnAction(_ ->
                    ChainController.this.viewModel.setEnabled(getIndex(), this.enabledBox.isSelected()));
        }

        @Override
        protected void updateItem(final Row row, final boolean empty) {
            super.updateItem(row, empty);
            this.subscription.unsubscribe();
            if (empty || row == null) {
                this.subscription = Subscription.EMPTY;
                setText(null);
                setGraphic(null);
            } else {
                this.subscription = Subscription.combine(row.enabled().subscribe(this.enabledBox::setSelected),
                        row.text().subscribe(this::setText));
                setGraphic(this.enabledBox);
            }
        }
    }

    @FXML
    private void handleKeyPressed(final KeyEvent event) {
        if (event.getCode() == KeyCode.DELETE) {
            this.viewModel.remove();
            event.consume();
        }
    }

    @FXML
    private void handleAddConvolution() {
        this.viewModel.addConvolution();
    }

    @FXML
    private void handleAddGradient() {
        this.viewModel.addGradient();
    }

    @FXML
    private void handleAddColor() {
        this.viewModel.addColor();
    }

    @FXML
    private void handleUp() {
        this.viewModel.moveUp();
    }

    @FXML
    private void handleDown() {
        this.viewModel.moveDown();
    }

    @FXML
    private void handleDuplicate() {
        this.viewModel.duplicate();
    }

    @FXML
    private void handleRemove() {
        this.viewModel.remove();
    }
}
