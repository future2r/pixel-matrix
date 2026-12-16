package name.ulbricht.pixelmatrix.view;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import javafx.beans.binding.BooleanExpression;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.image.ImageFiles;

/// Binds the controls of the main window to the [MainViewModel] and forwards the commands to it.
public final class MainViewController {

    private static final KeyCombination UNDO = KeyCombination.valueOf("Shortcut+Z");
    private static final KeyCombination REDO = KeyCombination.valueOf("Shortcut+Y");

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
    private MenuItem undoMenuItem;
    @FXML
    private MenuItem redoMenuItem;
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
    private CheckMenuItem laboratoryMenuItem;
    @FXML
    private RadioMenuItem javaMenuItem;
    @FXML
    private RadioMenuItem vectorMenuItem;
    @FXML
    private Button undoButton;
    @FXML
    private Button redoButton;
    @FXML
    private Button originalButton;
    @FXML
    private SplitPane splitPane;
    @FXML
    private Node laboratoryPane;
    @FXML
    private Label sizeLabel;
    @FXML
    private Label positionLabel;
    @FXML
    private Label colorLabel;
    @FXML
    private Label loadingLabel;
    @FXML
    private Label timeLabel;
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
        initializeEngines();
        initializeLaboratory();
        initializeStatusBar();
        initializeKeys();
    }

    private void initializeTabs() {
        final var selected = this.viewModel.selectedProperty();
        this.imagePane.imageProperty().bind(selected);
        this.imagePane.pictureProperty().bind(this.viewModel.picture());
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

    private void initializeEngines() {
        final var type = this.viewModel.engineTypeProperty();
        this.vectorMenuItem.setDisable(!EngineType.VECTOR.isAvailable());
        this.javaMenuItem.setUserData(EngineType.JAVA);
        this.vectorMenuItem.setUserData(EngineType.VECTOR);
        List.of(this.javaMenuItem, this.vectorMenuItem).forEach(item -> {
            type.subscribe(selected -> item.setSelected(item.getUserData() == selected));
            item.setOnAction(_ -> type.set((EngineType) item.getUserData()));
        });
    }

    private void initializeLaboratory() {
        final var visible = this.viewModel.laboratoryVisibleProperty();
        this.laboratoryMenuItem.selectedProperty().bindBidirectional(visible);
        visible.subscribe(shown -> {
            final var items = this.splitPane.getItems();
            if (!shown) {
                items.remove(this.laboratoryPane);
            } else if (!items.contains(this.laboratoryPane)) {
                items.add(this.laboratoryPane);
            }
        });
        final var canUndo = BooleanExpression.booleanExpression(this.viewModel.canUndo());
        this.undoMenuItem.disableProperty().bind(canUndo.not());
        this.undoButton.disableProperty().bind(canUndo.not());
        final var canRedo = BooleanExpression.booleanExpression(this.viewModel.canRedo());
        this.redoMenuItem.disableProperty().bind(canRedo.not());
        this.redoButton.disableProperty().bind(canRedo.not());
        this.originalButton.armedProperty().subscribe(this.viewModel.originalVisibleProperty()::set);
    }

    private void initializeKeys() {
        this.rootPane.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
        this.rootPane.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (event.getCode() == KeyCode.SPACE) {
                this.viewModel.originalVisibleProperty().set(false);
            }
        });
        // another window may get the release of the key
        this.rootPane.sceneProperty().flatMap(Scene::windowProperty).flatMap(Window::focusedProperty)
                .subscribe(_ -> this.viewModel.originalVisibleProperty().set(false));
    }

    private void handleKeyPressed(final KeyEvent event) {
        if (UNDO.match(event)) {
            // text fields would undo only their own text
            this.viewModel.undo();
            event.consume();
        } else if (REDO.match(event)) {
            this.viewModel.redo();
            event.consume();
        } else if (event.getCode() == KeyCode.ESCAPE) {
            this.viewModel.releasePin();
        } else if (event.getCode() == KeyCode.SPACE && !isSpaceUsed()) {
            this.viewModel.originalVisibleProperty().set(true);
            event.consume();
        }
    }

    /// Whether the control with the focus needs the space bar itself, such as text fields and buttons.
    private boolean isSpaceUsed() {
        final var owner = this.rootPane.getScene().getFocusOwner();
        return owner != null && owner != this.imagePane && owner != this.tabPane;
    }

    private void initializeStatusBar() {
        this.sizeLabel.textProperty().bind(this.viewModel.sizeText());
        this.positionLabel.textProperty().bind(this.viewModel.positionText());
        this.colorLabel.textProperty().bind(this.viewModel.colorText());
        this.loadingLabel.textProperty().bind(this.viewModel.loadingText());
        this.timeLabel.textProperty().bind(this.viewModel.timeText());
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
    private void handleUndo() {
        this.viewModel.undo();
    }

    @FXML
    private void handleRedo() {
        this.viewModel.redo();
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
