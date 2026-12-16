package name.ulbricht.pixelmatrix.view;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.image.ImageFiles;

/// Binds the controls of the main window to the [MainViewModel] and forwards the commands to it.
public final class MainViewController {

    private final MainViewModel viewModel;
    /// Shared by all tabs: the content of the selected one.
    private final ImagePane imagePane = new ImagePane();

    @FXML
    private Parent rootPane;
    @FXML
    private TabPane tabPane;
    @FXML
    private Label emptyLabel;
    @FXML
    private MenuItem closeMenuItem;
    @FXML
    private MenuItem zoomInMenuItem;
    @FXML
    private MenuItem zoomOutMenuItem;
    @FXML
    private MenuItem fitMenuItem;
    @FXML
    private MenuItem originalSizeMenuItem;
    @FXML
    private CheckMenuItem gridMenuItem;
    @FXML
    private Label sizeLabel;
    @FXML
    private Label positionLabel;
    @FXML
    private Label colorLabel;
    @FXML
    private Label loadingLabel;
    @FXML
    private Node zoomBox;
    @FXML
    private Slider zoomSlider;
    @FXML
    private Label zoomLabel;

    /// Creates the controller; used by [MainView].
    ///
    /// @param viewModel the state to show
    MainViewController(final MainViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        initializeTabs();
        initializeMenu();
        initializeStatusBar();
    }

    private void initializeTabs() {
        final var selected = this.viewModel.selectedProperty();
        this.imagePane.imageProperty().bind(selected);
        this.imagePane.gridVisibleProperty().bind(this.viewModel.gridVisibleProperty());
        this.viewModel.getImages().addListener((ListChangeListener<ImageViewModel>) change -> {
            while (change.next()) {
                this.tabPane.getTabs().removeIf(tab -> change.getRemoved().contains(imageOf(tab)));
                change.getAddedSubList().stream().map(this::createTab).forEach(this.tabPane.getTabs()::add);
            }
        });
        selected.subscribe(this::showSelected);
        this.tabPane.getSelectionModel().selectedItemProperty().subscribe(tab -> {
            if (tab != null) {
                selected.set(imageOf(tab));
            }
        });
        this.tabPane.visibleProperty().bind(selected.isNotNull());
        this.emptyLabel.visibleProperty().bind(selected.isNull());
    }

    private Tab createTab(final ImageViewModel image) {
        final var tab = new Tab(image.getName());
        tab.setUserData(image);
        tab.setTooltip(new Tooltip(image.getFile().toString()));
        tab.setOnCloseRequest(event -> {
            // the tab disappears together with its image
            event.consume();
            this.viewModel.close(image);
        });
        return tab;
    }

    private static ImageViewModel imageOf(final Tab tab) {
        return (ImageViewModel) tab.getUserData();
    }

    private void showSelected(final ImageViewModel image) {
        this.tabPane.getTabs().stream().filter(tab -> imageOf(tab) == image).findFirst().ifPresent(tab -> {
            this.tabPane.getTabs().forEach(other -> other.setContent(null));
            tab.setContent(this.imagePane);
            this.tabPane.getSelectionModel().select(tab);
        });
    }

    private void initializeMenu() {
        final var nothingOpen = this.viewModel.selectedProperty().isNull();
        List.of(this.closeMenuItem, this.zoomInMenuItem, this.zoomOutMenuItem, this.fitMenuItem,
                this.originalSizeMenuItem).forEach(item -> item.disableProperty().bind(nothingOpen));
        this.gridMenuItem.selectedProperty().bindBidirectional(this.viewModel.gridVisibleProperty());
    }

    private void initializeStatusBar() {
        this.sizeLabel.textProperty().bind(this.viewModel.sizeText());
        this.positionLabel.textProperty().bind(this.viewModel.positionText());
        this.colorLabel.textProperty().bind(this.viewModel.colorText());
        this.loadingLabel.textProperty().bind(this.viewModel.loadingText());
        this.zoomLabel.textProperty().bind(this.viewModel.zoomText());
        this.zoomBox.visibleProperty().bind(this.viewModel.selectedProperty().isNotNull());
        this.zoomSlider.setMin(MainViewModel.MIN_ZOOM_LEVEL);
        this.zoomSlider.setMax(MainViewModel.MAX_ZOOM_LEVEL);
        this.zoomSlider.valueProperty().bindBidirectional(this.viewModel.zoomLevelProperty());
    }

    @FXML
    private void handleOpen() {
        final var chooser = new FileChooser();
        chooser.setTitle(Messages.format("open.title"));
        chooser.getExtensionFilters().setAll(
                new ExtensionFilter(Messages.format("open.images"),
                        ImageFiles.readableExtensions().stream().map(extension -> "*." + extension).toList()),
                new ExtensionFilter(Messages.format("open.allFiles"), "*.*"));
        // the dialog does not open with a folder that is gone
        this.viewModel.getLastFolder().map(Path::toFile).filter(File::isDirectory)
                .ifPresent(chooser::setInitialDirectory);
        final var files = chooser.showOpenMultipleDialog(this.rootPane.getScene().getWindow());
        if (files != null) {
            this.viewModel.open(files.stream().map(File::toPath).toList(), this::showFailures);
        }
    }

    private void showFailures(final List<OpenFailure> failures) {
        final var alert = new Alert(AlertType.ERROR,
                failures.stream().map(OpenFailure::message).collect(Collectors.joining("\n")));
        alert.initOwner(this.rootPane.getScene().getWindow());
        alert.setTitle(Messages.format("open.failed.title"));
        alert.setHeaderText(Messages.format("open.failed.header", failures.size()));
        alert.show();
    }

    @FXML
    private void handleClose() {
        this.viewModel.closeSelected();
    }

    @FXML
    private void handleExit() {
        this.rootPane.getScene().getWindow().hide();
    }

    @FXML
    private void handleZoomIn() {
        this.viewModel.zoomIn();
    }

    @FXML
    private void handleZoomOut() {
        this.viewModel.zoomOut();
    }

    @FXML
    private void handleFit() {
        this.viewModel.fit();
    }

    @FXML
    private void handleOriginalSize() {
        this.viewModel.showOriginalSize();
    }
}
