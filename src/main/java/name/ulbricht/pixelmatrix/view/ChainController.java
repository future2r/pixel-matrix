package name.ulbricht.pixelmatrix.view;

import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.util.Subscription;

import name.ulbricht.pixelmatrix.view.ChainViewModel.Row;

/// Binds the list of steps to the [ChainViewModel] and forwards the commands to it.
final class ChainController {

    private static final PseudoClass DROP_TARGET = PseudoClass.getPseudoClass("drop-target");

    private final ChainViewModel viewModel;
    private final LibraryViewModel library;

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

    ChainController(final ChainViewModel viewModel, final LibraryViewModel library) {
        this.viewModel = viewModel;
        this.library = library;
    }

    @FXML
    private void initialize() {
        this.stepList.setCellFactory(_ -> new StepCell());
        this.stepList.setItems(this.viewModel.getRows());
        final var selection = this.stepList.getSelectionModel();
        this.viewModel.selectedProperty().subscribe(_ -> showSelection());
        selection.selectedIndexProperty().subscribe(index -> {
            this.viewModel.select(index.intValue());
            if (index.intValue() < 0) {
                // the user can remove the selection of the list, but there is always a selected step
                Platform.runLater(this::showSelection);
            }
        });

        this.addButton.disableProperty().bind(this.viewModel.canAdd().not());
        this.upButton.disableProperty().bind(this.viewModel.canMoveUp().not());
        this.downButton.disableProperty().bind(this.viewModel.canMoveDown().not());
        this.duplicateButton.disableProperty().bind(this.viewModel.canEdit().not());
        this.removeButton.disableProperty().bind(this.viewModel.canEdit().not());
    }

    private void showSelection() {
        final var selection = this.stepList.getSelectionModel();
        final var index = this.viewModel.selectedProperty().get();
        if (selection.getSelectedIndex() != index) {
            selection.clearAndSelect(index);
            this.stepList.scrollTo(index);
        }
    }

    @FXML
    private void handleDragDropped(final DragEvent event) {
        dropPreset(event, this.viewModel.getRows().size());
    }

    @FXML
    private void acceptPreset(final DragEvent event) {
        if (event.getDragboard().hasContent(LibraryController.PRESET) && this.viewModel.canAdd().get()) {
            event.acceptTransferModes(TransferMode.COPY);
            event.consume();
        }
    }

    private void dropPreset(final DragEvent event, final int index) {
        if (event.getDragboard().hasContent(LibraryController.PRESET)) {
            this.library.getDragged().ifPresent(preset -> this.viewModel.insert(index, preset.chain()));
            event.setDropCompleted(true);
            event.consume();
        }
    }

    /// A step with its switch.
    private final class StepCell extends ListCell<Row> {

        @FXML
        private CheckBox enabledBox;
        private Subscription subscription = Subscription.EMPTY;

        StepCell() {
            Fxml.load(this);
        }

        @FXML
        private void handleDragOver(final DragEvent event) {
            acceptPreset(event);
            pseudoClassStateChanged(DROP_TARGET, event.isAccepted());
        }

        @FXML
        private void handleDragExited() {
            pseudoClassStateChanged(DROP_TARGET, false);
        }

        @FXML
        private void handleDragDropped(final DragEvent event) {
            dropPreset(event, isEmpty() ? ChainController.this.viewModel.getRows().size() : getIndex());
        }

        @FXML
        private void handleEnabled() {
            ChainController.this.viewModel.setEnabled(getIndex(), this.enabledBox.isSelected());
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
