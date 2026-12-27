package name.ulbricht.pixelmatrix.view;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import javafx.application.ColorScheme;
import javafx.beans.binding.BooleanExpression;
import javafx.beans.property.ObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.settings.Appearance;

/// Binds the controls of the main window to the [MainViewModel] and forwards the commands to it.
public final class MainViewController {

    private static final KeyCombination UNDO = KeyCombination.valueOf("Shortcut+Z");
    private static final KeyCombination REDO = KeyCombination.valueOf("Shortcut+Y");

    private final MainViewModel viewModel;

    /// Shared by all tabs: the content of the selected one.
    @FXML
    private ImagePane imagePane;
    @FXML
    private Parent rootPane;
    @FXML
    private TabPane tabPane;
    @FXML
    private Label emptyLabel;
    @FXML
    private MenuItem openMenuItem;
    @FXML
    private MenuItem saveMenuItem;
    @FXML
    private MenuItem saveAsMenuItem;
    @FXML
    private MenuItem copyMenuItem;
    @FXML
    private Menu recentMenu;
    @FXML
    private Menu samplesMenu;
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
    private CheckMenuItem libraryMenuItem;
    @FXML
    private RadioMenuItem javaMenuItem;
    @FXML
    private RadioMenuItem vectorMenuItem;
    @FXML
    private RadioMenuItem systemMenuItem;
    @FXML
    private RadioMenuItem lightMenuItem;
    @FXML
    private RadioMenuItem darkMenuItem;
    @FXML
    private Button openButton;
    @FXML
    private Button saveButton;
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
    private Node libraryPane;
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
    private Dialogs dialogs;
    private SaveAndClose saveAndClose;

    /// Creates the controller; used by [MainView].
    ///
    /// @param viewModel the state to show
    MainViewController(final MainViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @FXML
    private void initialize() {
        this.dialogs = new Dialogs(this.rootPane);
        this.saveAndClose = new SaveAndClose(this.viewModel, this.dialogs,
                () -> this.rootPane.getScene().getWindow().hide());
        initializeTabs();
        initializeMenu();
        initializeUndo();
        initializeFiles();
        initializeEngines();
        initializeAppearance();
        initializeSides();
        initializeWindow();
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
        final var tab = new ImageTab(image);
        tab.setOnCloseRequest(event -> {
            // the tab disappears together with its image, if it does
            event.consume();
            this.saveAndClose.close(image);
        });
        return tab;
    }

    private static ImageViewModel imageOf(final Tab tab) {
        return ((ImageTab) tab).getImage();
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
        List.of(this.saveMenuItem, this.saveAsMenuItem, this.copyMenuItem, this.closeMenuItem,
                this.zoomInMenuItem, this.zoomOutMenuItem, this.fitMenuItem,
                this.originalSizeMenuItem).forEach(item -> item.disableProperty().bind(nothingOpen));
        this.saveButton.disableProperty().bind(nothingOpen);
        Map.of(this.openButton, this.openMenuItem, this.saveButton, this.saveMenuItem, this.undoButton,
                this.undoMenuItem, this.redoButton, this.redoMenuItem).forEach((button, item) ->
                        button.getTooltip().setText(Messages.format("tool.hint", button.getAccessibleText(),
                                item.getAccelerator().getDisplayText())));
        this.gridMenuItem.selectedProperty().bindBidirectional(this.viewModel.gridVisibleProperty());
        this.originalButton.armedProperty().subscribe(this.viewModel.originalVisibleProperty()::set);
    }

    private void initializeUndo() {
        final var canUndo = BooleanExpression.booleanExpression(this.viewModel.canUndo());
        this.undoMenuItem.disableProperty().bind(canUndo.not());
        this.undoButton.disableProperty().bind(canUndo.not());
        final var canRedo = BooleanExpression.booleanExpression(this.viewModel.canRedo());
        this.redoMenuItem.disableProperty().bind(canRedo.not());
        this.redoButton.disableProperty().bind(canRedo.not());
    }

    private void initializeEngines() {
        this.vectorMenuItem.setDisable(!EngineType.VECTOR.isAvailable());
        bindChoice(this.viewModel.engineTypeProperty(),
                Map.of(EngineType.JAVA, this.javaMenuItem, EngineType.VECTOR, this.vectorMenuItem));
    }

    private void initializeAppearance() {
        final var appearance = this.viewModel.appearanceProperty();
        bindChoice(appearance, Map.of(Appearance.SYSTEM, this.systemMenuItem, Appearance.LIGHT, this.lightMenuItem,
                Appearance.DARK, this.darkMenuItem));
        this.rootPane.sceneProperty().subscribe(scene -> {
            if (scene != null) {
                // of the scene and not of the root, so that menus and dialogs get it, too
                scene.getStylesheets().add(getClass().getResource("MainView.css").toExternalForm());
                appearance.subscribe(selected -> scene.getPreferences().setColorScheme(switch (selected) {
                    case SYSTEM -> null;
                    case LIGHT -> ColorScheme.LIGHT;
                    case DARK -> ColorScheme.DARK;
                }));
            }
        });
    }

    private static <T> void bindChoice(final ObjectProperty<T> property, final Map<T, RadioMenuItem> items) {
        items.forEach((value, item) -> {
            property.subscribe(selected -> item.setSelected(value == selected));
            item.setOnAction(_ -> property.set(value));
        });
    }

    private void initializeSides() {
        this.laboratoryMenuItem.selectedProperty().bindBidirectional(this.viewModel.laboratoryVisibleProperty());
        this.libraryMenuItem.selectedProperty().bindBidirectional(this.viewModel.libraryVisibleProperty());
        SidePanes.install(this.viewModel, this.splitPane, this.libraryPane, this.laboratoryPane);
    }

    private void initializeWindow() {
        this.rootPane.sceneProperty().flatMap(Scene::windowProperty).subscribe(window -> {
            if (window != null) {
                window.setOnCloseRequest(event -> {
                    // hides the window itself, perhaps later
                    event.consume();
                    handleExit();
                });
            }
        });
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
        return owner != this.imagePane && owner != this.tabPane;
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

    private void initializeFiles() {
        for (final var sample : SampleImage.values()) {
            final var item = new MenuItem(Messages.format("sample." + sample));
            item.setOnAction(_ -> this.viewModel.open(sample));
            this.samplesMenu.getItems().add(item);
        }
        this.viewModel.getRecentFiles().addListener((ListChangeListener<Path>) _ -> showRecentFiles());
        showRecentFiles();
    }

    private void showRecentFiles() {
        this.recentMenu.getItems().setAll(this.viewModel.getRecentFiles().stream().map(file -> {
            final var item = new MenuItem(file.toString());
            item.setMnemonicParsing(false);
            item.setOnAction(_ -> open(List.of(file)));
            return item;
        }).toList());
        this.recentMenu.setDisable(this.viewModel.getRecentFiles().isEmpty());
    }

    private boolean isPresetOverImage(final DragEvent event) {
        return event.getDragboard().hasContent(LibraryController.PRESET)
                && this.imagePane.getScene() != null
                && this.imagePane.contains(this.imagePane.sceneToLocal(event.getSceneX(), event.getSceneY()));
    }

    @FXML
    private void handleDragOver(final DragEvent event) {
        if (event.getDragboard().hasFiles() || isPresetOverImage(event)) {
            event.acceptTransferModes(TransferMode.COPY);
            event.consume();
        }
    }

    @FXML
    private void handleDragDropped(final DragEvent event) {
        if (event.getDragboard().hasFiles()) {
            open(event.getDragboard().getFiles().stream().map(File::toPath).toList());
            event.setDropCompleted(true);
            event.consume();
        } else if (isPresetOverImage(event)) {
            this.viewModel.getLibrary().getDragged().ifPresent(this.viewModel.getLibrary()::add);
            event.setDropCompleted(true);
            event.consume();
        }
    }

    @FXML
    private void handleOpen() {
        final var chooser = this.dialogs.createFileChooser(Messages.format("open.title"),
                this.viewModel.getLastFolder(),
                new ExtensionFilter(Messages.format("open.images"),
                        Dialogs.anyCasePatterns(ImageFiles.readableExtensions())),
                new ExtensionFilter(Messages.format("open.allFiles"), Dialogs.ALL_FILES));
        final var files = chooser.showOpenMultipleDialog(this.rootPane.getScene().getWindow());
        if (files != null) {
            this.viewModel.rememberFolder(files.getFirst().toPath());
            open(files.stream().map(File::toPath).toList());
        }
    }

    private void open(final List<Path> files) {
        this.viewModel.open(files, failures -> this.dialogs.show(AlertType.ERROR,
                Messages.format("open.failed.title"), Messages.format("open.failed.header", failures.size()),
                failures.stream().map(OpenFailure::message).collect(Collectors.joining("\n"))));
    }

    @FXML
    private void handleSave() {
        withSelected(this.saveAndClose::save);
    }

    @FXML
    private void handleSaveAs() {
        withSelected(this.saveAndClose::saveAs);
    }

    private void withSelected(final Consumer<ImageViewModel> action) {
        final var image = this.viewModel.selectedProperty().get();
        if (image != null) {
            action.accept(image);
        }
    }

    @FXML
    private void handleClose() {
        withSelected(this.saveAndClose::close);
    }

    @FXML
    private void handleExit() {
        this.saveAndClose.closeWindow();
    }

    @FXML
    private void handleCopy() {
        this.viewModel.requestResult(result -> result.ifPresentOrElse(MainViewController::copy,
                () -> this.dialogs.show(AlertType.ERROR, Messages.format("menu.edit.copy"), null,
                        Messages.format("status.outOfMemory"))));
    }

    private static void copy(final PixelImage image) {
        final var content = new ClipboardContent();
        content.putImage(ImageExchange.toFx(image));
        Clipboard.getSystemClipboard().setContent(content);
    }

    @FXML
    private void handlePaste() {
        final var clipboard = Clipboard.getSystemClipboard();
        // a copied file may come with an icon as its image
        final var image = clipboard.hasFiles() ? null : clipboard.getImage();
        if (clipboard.hasFiles()) {
            open(clipboard.getFiles().stream().map(File::toPath).toList());
        } else if (image != null) {
            this.viewModel.paste(ImageExchange.fromFx(image));
        } else {
            this.dialogs.show(AlertType.INFORMATION, Messages.format("paste.title"), null,
                    Messages.format("paste.nothing"));
        }
    }

    @FXML
    private void handleAbout() {
        this.dialogs.showAbout(new AboutViewModel());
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
