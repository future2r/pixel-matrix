package name.ulbricht.pixelmatrix.view;

import java.io.File;
import java.nio.file.Path;
import java.util.HashMap;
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
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DragEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.settings.Appearance;
import name.ulbricht.pixelmatrix.settings.Settings.Side;

/// Binds the controls of the main window to the [MainViewModel] and forwards the commands to it.
public final class MainViewController {

    private static final KeyCombination UNDO = KeyCombination.valueOf("Shortcut+Z");
    private static final KeyCombination REDO = KeyCombination.valueOf("Shortcut+Y");
    private static final double DEFAULT_LIBRARY_WIDTH = 280;
    private static final double DEFAULT_LABORATORY_WIDTH = 345;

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
        initializeFiles();
        initializeEngines();
        initializeAppearance();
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
        final var tab = new Tab();
        tab.textProperty().bind(image.titleText());
        tab.setUserData(image);
        final var tooltip = new Tooltip();
        tooltip.textProperty().bind(image.locationText());
        tab.setTooltip(tooltip);
        tab.setOnCloseRequest(event -> {
            // the tab disappears together with its image, if it does
            event.consume();
            close(image);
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
        List.of(this.saveMenuItem, this.saveAsMenuItem, this.copyMenuItem, this.closeMenuItem,
                this.zoomInMenuItem, this.zoomOutMenuItem, this.fitMenuItem,
                this.originalSizeMenuItem).forEach(item -> item.disableProperty().bind(nothingOpen));
        this.zoomInMenuItem.setAccelerator(ZoomCombination.PLUS);
        this.zoomOutMenuItem.setAccelerator(ZoomCombination.MINUS);
        this.fitMenuItem.setAccelerator(ZoomCombination.ZERO);
        this.originalSizeMenuItem.setAccelerator(ZoomCombination.ONE);
        this.saveButton.disableProperty().bind(nothingOpen);
        Map.of(this.openButton, this.openMenuItem, this.saveButton, this.saveMenuItem, this.undoButton,
                this.undoMenuItem, this.redoButton, this.redoMenuItem).forEach((button, item) ->
                        button.setTooltip(new Tooltip(Messages.format("tool.hint", button.getAccessibleText(),
                                item.getAccelerator().getDisplayText()))));
        this.gridMenuItem.selectedProperty().bindBidirectional(this.viewModel.gridVisibleProperty());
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

    private void initializeLaboratory() {
        final var items = this.splitPane.getItems();
        final var laboratoryVisible = this.viewModel.laboratoryVisibleProperty();
        this.laboratoryMenuItem.selectedProperty().bindBidirectional(laboratoryVisible);
        laboratoryVisible.subscribe(shown -> showSide(this.laboratoryPane, shown, items.size()));
        final var libraryVisible = this.viewModel.libraryVisibleProperty();
        this.libraryMenuItem.selectedProperty().bindBidirectional(libraryVisible);
        libraryVisible.subscribe(shown -> showSide(this.libraryPane, shown, 0));
        this.splitPane.widthProperty().subscribe((before, _) -> {
            if (before.doubleValue() <= 0) {
                restoreWidths();
            }
        });
        // the end of dragging a divider, which consumes the event
        this.splitPane.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            // the middle of a divider is a node of its own
            if (event.getTarget() instanceof final Node node && (isDivider(node) || isDivider(node.getParent()))) {
                rememberWidths();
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

    private static boolean isDivider(final Node node) {
        return node != null && node.getStyleClass().contains("split-pane-divider");
    }

    private void showSide(final Node side, final boolean shown, final int index) {
        final var items = this.splitPane.getItems();
        if (!shown) {
            items.remove(side);
        } else if (!items.contains(side)) {
            items.add(index, side);
        }
        restoreWidths();
    }

    /// Gives the areas at the sides the widths they had last.
    private void restoreWidths() {
        final var total = this.splitPane.getWidth();
        final var dividers = this.splitPane.getDividers();
        if (total <= 0 || dividers.isEmpty()) {
            return;
        }
        if (this.splitPane.getItems().contains(this.libraryPane)) {
            dividers.getFirst().setPosition(
                    this.viewModel.getWidth(Side.LIBRARY).orElse(DEFAULT_LIBRARY_WIDTH) / total);
        }
        if (this.splitPane.getItems().contains(this.laboratoryPane)) {
            dividers.getLast().setPosition(
                    1 - this.viewModel.getWidth(Side.LABORATORY).orElse(DEFAULT_LABORATORY_WIDTH) / total);
        }
    }

    /// Remembers the widths including half of the dividers, like [#restoreWidths()] needs them.
    private void rememberWidths() {
        final var total = this.splitPane.getWidth();
        final var dividers = this.splitPane.getDividers();
        if (this.splitPane.getItems().contains(this.libraryPane)) {
            this.viewModel.setWidth(Side.LIBRARY, dividers.getFirst().getPosition() * total);
        }
        if (this.splitPane.getItems().contains(this.laboratoryPane)) {
            this.viewModel.setWidth(Side.LABORATORY, (1 - dividers.getLast().getPosition()) * total);
        }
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
        this.dialogs = new Dialogs(this.rootPane);
        for (final var sample : SampleImage.values()) {
            final var item = new MenuItem(Messages.format("sample." + sample));
            item.setOnAction(_ -> this.viewModel.open(sample));
            this.samplesMenu.getItems().add(item);
        }
        this.viewModel.getRecentFiles().addListener((ListChangeListener<Path>) _ -> showRecentFiles());
        showRecentFiles();

        this.rootPane.setOnDragOver(event -> {
            if (event.getDragboard().hasFiles() || isPresetOverImage(event)) {
                event.acceptTransferModes(TransferMode.COPY);
                event.consume();
            }
        });
        this.rootPane.setOnDragDropped(this::handleDrop);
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

    private void handleDrop(final DragEvent event) {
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
        withSelected(image -> save(image, () -> { }));
    }

    @FXML
    private void handleSaveAs() {
        withSelected(image -> saveAs(image, () -> { }));
    }

    private void withSelected(final Consumer<ImageViewModel> action) {
        final var image = this.viewModel.selectedProperty().get();
        if (image != null) {
            action.accept(image);
        }
    }

    /// Saves an image. The first time, the user selects a file, so that the original is not overwritten by accident.
    private void save(final ImageViewModel image, final Runnable onSaved) {
        image.getSaveTarget().ifPresentOrElse(target -> write(image, target, onSaved), () -> saveAs(image, onSaved));
    }

    private void saveAs(final ImageViewModel image, final Runnable onSaved) {
        this.dialogs.askSaveTarget(image, this.viewModel.getLastFolder()).ifPresent(target -> {
            this.viewModel.rememberFolder(target.file());
            write(image, target, onSaved);
        });
    }

    private void write(final ImageViewModel image, final SaveTarget target, final Runnable onSaved) {
        this.viewModel.save(image, target, failure -> failure.ifPresentOrElse(
                message -> this.dialogs.show(AlertType.ERROR, Messages.format("save.title"),
                        Messages.format("save.failed.header"), message),
                onSaved));
    }

    @FXML
    private void handleClose() {
        withSelected(this::close);
    }

    private void close(final ImageViewModel image) {
        // the image may have been closed while it was being saved
        final var open = this.viewModel.getImages().contains(image);
        if (open && this.viewModel.isBeingSaved(image)) {
            this.viewModel.afterSaving(image, () -> close(image));
        } else if (open && image.modifiedProperty().get()) {
            // asks again if the image was changed while it was being saved
            askUnsaved(image, () -> close(image), () -> this.viewModel.close(image));
        } else {
            this.viewModel.close(image);
        }
    }

    @FXML
    private void handleExit() {
        exit(new HashMap<>());
    }

    /// Closes the window after asking about the changes of all images, one after the other.
    ///
    /// @param discarded the chains the user does not want to save
    private void exit(final Map<ImageViewModel, Chain> discarded) {
        final var unsaved = this.viewModel.getModifiedImages().stream()
                .filter(image -> !image.getChain().chain().equals(discarded.get(image))).findFirst();
        if (unsaved.isPresent()) {
            final var image = unsaved.get();
            askUnsaved(image, () -> exit(discarded), () -> {
                discarded.put(image, image.getChain().chain());
                exit(discarded);
            });
        } else if (this.viewModel.isSaving()) {
            // images may be changed until then
            this.viewModel.afterSaving(() -> exit(discarded));
        } else {
            this.rootPane.getScene().getWindow().hide();
        }
    }

    /// Asks about the changes of an image.
    ///
    /// @param image     the image, which comes to the front
    /// @param onSaved   runs after the image was saved
    /// @param onDiscard runs if the user does not want to save it
    private void askUnsaved(final ImageViewModel image, final Runnable onSaved, final Runnable onDiscard) {
        this.viewModel.selectedProperty().set(image);
        final Runnable reaction = switch (this.dialogs.askUnsaved(image.getName())) {
            case SAVE -> () -> save(image, onSaved);
            case DISCARD -> onDiscard;
            case CANCEL -> () -> { };
        };
        reaction.run();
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
