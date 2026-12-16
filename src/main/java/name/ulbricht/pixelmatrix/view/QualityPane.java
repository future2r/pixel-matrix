package name.ulbricht.pixelmatrix.view;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;

import name.ulbricht.pixelmatrix.Messages;

/// The content of the dialog for the quality of a JPEG file.
final class QualityPane extends HBox {

    @FXML
    private Slider qualitySlider;
    @FXML
    private Label qualityLabel;

    /// Creates the content.
    ///
    /// @param initial the quality to start with, from 0.01 to 1
    QualityPane(final double initial) {
        Fxml.load(this);
        this.qualityLabel.textProperty().bind(this.qualitySlider.valueProperty()
                .map(value -> Messages.format("save.qualityValue", Math.round(value.doubleValue()))));
        this.qualitySlider.setValue(Math.round(100 * initial));
    }

    /// {@return the selected quality in steps of 0.01}
    double getQuality() {
        return Math.round(this.qualitySlider.getValue()) / 100.0;
    }
}
