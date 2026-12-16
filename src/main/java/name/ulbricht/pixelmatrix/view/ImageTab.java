package name.ulbricht.pixelmatrix.view;

import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.Tooltip;

/// The tab of an opened image. Its content is set only while it is selected.
final class ImageTab extends Tab {

    private final ImageViewModel image;

    @FXML
    private Tooltip locationTooltip;

    ImageTab(final ImageViewModel image) {
        this.image = image;
        Fxml.load(this);
        textProperty().bind(image.titleText());
        this.locationTooltip.textProperty().bind(image.locationText());
    }

    ImageViewModel getImage() {
        return this.image;
    }
}
