package name.ulbricht.pixelmatrix.view;

import java.io.File;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.util.Subscription;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.preset.PresetLibrary;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Entry;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Item;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Note;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Section;

/// Binds the list of presets to the [LibraryViewModel] and forwards the commands to it.
final class LibraryController {

    /// Marks a dragged preset; [LibraryViewModel#getDragged()] returns it.
    static final DataFormat PRESET = new DataFormat("application/x-pixel-matrix-preset");

    private static final List<String> EXTENSIONS = List.of(PresetLibrary.EXTENSION.substring(1));
    private static final double THUMBNAIL_VIEW_SIZE = LibraryViewModel.THUMBNAIL_SIZE / 2.0;

    private final LibraryViewModel viewModel;
    private final MainViewModel main;
    private final TreeItem<Item> root = new TreeItem<>();
    private final Set<String> collapsed = new HashSet<>();

    @FXML
    private Parent rootPane;
    @FXML
    private TextField searchField;
    @FXML
    private TreeView<Item> presetTree;
    @FXML
    private Parent addButton;
    @FXML
    private MenuItem saveStepMenuItem;
    @FXML
    private MenuItem saveChainMenuItem;
    @FXML
    private MenuItem exportMenuItem;
    @FXML
    private MenuItem deleteMenuItem;
    private Dialogs dialogs;

    /// Creates the controller; used by [MainView].
    ///
    /// @param main the state of the main window
    LibraryController(final MainViewModel main) {
        this.main = main;
        this.viewModel = main.getLibrary();
    }

    @FXML
    private void initialize() {
        this.dialogs = new Dialogs(this.rootPane);
        this.searchField.textProperty().bindBidirectional(this.viewModel.searchProperty());
        this.presetTree.setRoot(this.root);
        this.presetTree.setCellFactory(_ -> new PresetCell());
        this.viewModel.sectionsProperty().subscribe(this::showSections);
        this.presetTree.getSelectionModel().selectedItemProperty().subscribe(item -> this.viewModel.selectedProperty()
                .set(item != null && item.getValue() instanceof final Entry entry ? entry.preset() : null));
        // the tree uses the key for editing
        this.presetTree.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ENTER) {
                handleAdd();
                event.consume();
            } else if (event.getCode() == KeyCode.DELETE) {
                handleDelete();
                event.consume();
            }
        });

        final var selected = this.viewModel.selectedProperty();
        final var nothingOpen = this.main.selectedProperty().isNull();
        final var noSteps = this.main.getChain().canEdit().not();
        this.addButton.disableProperty().bind(selected.isNull().or(nothingOpen));
        this.saveStepMenuItem.disableProperty().bind(noSteps);
        this.saveChainMenuItem.disableProperty().bind(noSteps);
        this.exportMenuItem.disableProperty().bind(selected.isNull());
        this.deleteMenuItem.disableProperty()
                .bind(selected.map(preset -> preset.file().isEmpty()).orElse(true));
    }

    private void showSections(final List<Section> sections) {
        final var selected = this.viewModel.selectedProperty().get();
        this.root.getChildren().setAll(sections.stream().map(this::createItem).toList());
        this.root.getChildren().stream().flatMap(section -> section.getChildren().stream())
                .filter(item -> item.getValue() instanceof final Entry entry && entry.preset().equals(selected))
                .findFirst().ifPresentOrElse(this.presetTree.getSelectionModel()::select,
                        this.presetTree.getSelectionModel()::clearSelection);
    }

    private TreeItem<Item> createItem(final Section section) {
        final var item = new TreeItem<Item>(section);
        section.items().stream().map(entry -> new TreeItem<>(entry)).forEach(item.getChildren()::add);
        // a search shows everything it has found
        final var searching = !this.searchField.getText().isBlank();
        item.setExpanded(searching || !this.collapsed.contains(section.text()));
        item.expandedProperty().subscribe((_, expanded) -> {
            if (searching) {
                return;
            }
            if (expanded) {
                this.collapsed.remove(section.text());
            } else {
                this.collapsed.add(section.text());
            }
        });
        return item;
    }

    /// A heading, a preset with its thumbnail or a note.
    private final class PresetCell extends TreeCell<Item> {

        private final ImageView thumbnail = new ImageView();
        private Subscription subscription = Subscription.EMPTY;

        PresetCell() {
            this.thumbnail.setPreserveRatio(true);
            this.thumbnail.setFitWidth(THUMBNAIL_VIEW_SIZE);
            this.thumbnail.setFitHeight(THUMBNAIL_VIEW_SIZE);
            setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && getItem() instanceof Entry) {
                    handleAdd();
                }
            });
            setOnDragDetected(this::startDrag);
            setOnDragDone(_ -> LibraryController.this.viewModel.setDragged(null));
        }

        private void startDrag(final MouseEvent event) {
            if (getItem() instanceof final Entry entry) {
                LibraryController.this.viewModel.setDragged(entry.preset());
                final var dragboard = startDragAndDrop(TransferMode.COPY);
                final var content = new ClipboardContent();
                content.put(PRESET, entry.text());
                dragboard.setContent(content);
                dragboard.setDragView(this.thumbnail.snapshot(null, null));
                event.consume();
            }
        }

        @Override
        protected void updateItem(final Item item, final boolean empty) {
            super.updateItem(item, empty);
            this.subscription.unsubscribe();
            this.subscription = Subscription.EMPTY;
            getStyleClass().removeAll("library-heading", "library-note");
            setText(empty || item == null ? null : item.text());
            setGraphic(null);
            switch (item) {
                case Section _ -> getStyleClass().add("library-heading");
                case Note _ -> getStyleClass().add("library-note");
                case final Entry entry -> {
                    setGraphic(this.thumbnail);
                    this.subscription = entry.thumbnailProperty().subscribe(image ->
                            this.thumbnail.setImage(image == null ? null : ImageExchange.toFx(image)));
                }
                case null -> { }
            }
        }
    }

    @FXML
    private void handleAdd() {
        final var preset = this.viewModel.selectedProperty().get();
        if (preset != null) {
            this.viewModel.add(preset);
        }
    }

    @FXML
    private void handleSaveStep() {
        save(this.viewModel.selectedStep());
    }

    @FXML
    private void handleSaveChain() {
        save(this.viewModel.wholeChain());
    }

    private void save(final Chain steps) {
        this.dialogs.askPresetName()
                .filter(name -> !this.viewModel.isUsed(name) || this.dialogs.confirmReplace(name))
                .ifPresent(name -> this.viewModel.save(name, steps, this::showFailure));
    }

    @FXML
    private void handleImport() {
        final var chooser = this.dialogs.createFileChooser(Messages.format("library.import.title"),
                this.main.getLastFolder(), createFilter(Dialogs.anyCasePatterns(EXTENSIONS)));
        final var files = chooser.showOpenMultipleDialog(this.rootPane.getScene().getWindow());
        if (files != null) {
            this.main.rememberFolder(files.getFirst().toPath());
            this.viewModel.importFiles(files.stream().map(File::toPath).toList(), this::showFailure);
        }
    }

    @FXML
    private void handleExport() {
        final var preset = this.viewModel.selectedProperty().get();
        final var chooser = this.dialogs.createFileChooser(Messages.format("library.export.title"),
                this.main.getLastFolder(), createFilter(Dialogs.patterns(EXTENSIONS)));
        chooser.setInitialFileName(PresetLibrary.toFileName(preset.name()) + PresetLibrary.EXTENSION);
        final var file = chooser.showSaveDialog(this.rootPane.getScene().getWindow());
        if (file != null) {
            this.main.rememberFolder(file.toPath());
            this.viewModel.exportFile(preset, file.toPath(), this::showFailure);
        }
    }

    private static ExtensionFilter createFilter(final List<String> patterns) {
        return new ExtensionFilter(Messages.format("library.files"), patterns);
    }

    @FXML
    private void handleDelete() {
        final var preset = this.viewModel.selectedProperty().get();
        if (preset != null && preset.file().isPresent()
                && this.dialogs.confirm(Messages.format("library.delete.title"),
                        Messages.format("library.delete.header", preset.name()),
                        Messages.format("library.delete.text"), Messages.format("library.delete.action"))) {
            this.viewModel.delete(preset, this::showFailure);
        }
    }

    private void showFailure(final String message) {
        this.dialogs.show(AlertType.ERROR, Messages.format("library.title"),
                Messages.format("library.failed.header"), message);
    }
}
