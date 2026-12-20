package name.ulbricht.pixelmatrix.view;

import javafx.fxml.FXML;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;

/// The content of the dialog about the application, with its icon, version and the software it runs on.
final class AboutPane extends DialogPane {

    @FXML
    private Label versionLabel;
    @FXML
    private Label javaLabel;
    @FXML
    private Label javaFxLabel;
    @FXML
    private Label systemLabel;

    /// Creates the content.
    ///
    /// @param viewModel the texts to show
    AboutPane(final AboutViewModel viewModel) {
        Fxml.load(this);
        this.versionLabel.setText(viewModel.getVersionText());
        this.javaLabel.setText(viewModel.getJavaText());
        this.javaFxLabel.setText(viewModel.getJavaFxText());
        this.systemLabel.setText(viewModel.getSystemText());
    }
}
