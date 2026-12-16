package name.ulbricht.pixelmatrix.view;

import java.util.List;

import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.view.LensViewModel.Cell;
import name.ulbricht.pixelmatrix.view.LensViewModel.Channel;
import name.ulbricht.pixelmatrix.view.LensViewModel.Content;

/// Binds the pixel lens to the [LensViewModel].
final class LensController {

    /// Above this brightness, black text is easier to read than white text.
    private static final int MIDDLE_BRIGHTNESS = 140;

    private final LensViewModel viewModel;

    @FXML
    private ComboBox<Channel> channelBox;
    @FXML
    private Label titleLabel;
    @FXML
    private GridPane cellGrid;
    @FXML
    private Label calculationLabel;

    LensController(final LensViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        this.channelBox.getItems().setAll(Channel.values());
        this.channelBox.setConverter(new ValueConverter<>(channel -> Messages.format("channel." + channel)));
        this.channelBox.valueProperty().bindBidirectional(this.viewModel.channelProperty());
        this.viewModel.contentProperty().subscribe(this::show);
    }

    private void show(final Content content) {
        this.titleLabel.setText(content.title());
        this.calculationLabel.setText(String.join("\n", content.lines()));
        final var cells = content.cells();
        // a color step shows all channels
        this.channelBox.setVisible(!cells.isEmpty());
        this.cellGrid.setManaged(!cells.isEmpty());
        this.cellGrid.setVisible(!cells.isEmpty());
        if (cells.size() != this.cellGrid.getChildren().size()) {
            createLabels(cells, content.columns());
        }
        for (var i = 0; i < cells.size(); i++) {
            show((Label) this.cellGrid.getChildren().get(i), cells.get(i));
        }
    }

    private void createLabels(final List<Cell> cells, final int columns) {
        this.cellGrid.getChildren().clear();
        for (var i = 0; i < cells.size(); i++) {
            final var label = new Label();
            label.getStyleClass().add("lens-cell");
            if (i == cells.size() / 2) {
                label.getStyleClass().add("lens-center");
            }
            this.cellGrid.add(label, i % columns, i / columns);
        }
    }

    private static void show(final Label label, final Cell cell) {
        final var red = cell.argb() >> 16 & 0xFF;
        final var green = cell.argb() >> 8 & 0xFF;
        final var blue = cell.argb() & 0xFF;
        label.setText(cell.value() + "\n" + cell.weight());
        final var textColor = (299 * red + 587 * green + 114 * blue) / 1000 > MIDDLE_BRIGHTNESS ? "black" : "white";
        label.setStyle("-fx-background-color: rgb(" + red + ", " + green + ", " + blue + "); -fx-text-fill: "
                + textColor + ";");
    }
}
