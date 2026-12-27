package name.ulbricht.pixelmatrix.view;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TreeCell;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;

/// The content of the main window for the tests, in a scene without a stage. It is used on the JavaFX thread.
final class MainWindow {

    static final int WIDTH = 1280;
    static final int HEIGHT = 720;

    private final MainViewModel viewModel;
    private final Parent root;
    private final Scene scene;

    /// Creates a window that reads files at once.
    ///
    /// @param folder the folder of the presets
    MainWindow(final Path folder) throws IOException {
        this(TestModels.create(folder));
    }

    MainWindow(final MainViewModel viewModel) throws IOException {
        this.viewModel = viewModel;
        this.root = MainView.load(this.viewModel);
        this.scene = new Scene(this.root, WIDTH, HEIGHT);
        layout();
    }

    /// Creates a window with an opened image of 30 x 20 pixels.
    static MainWindow withImage(final Path folder) throws IOException {
        final var window = new MainWindow(folder);
        window.open(TestImages.write(folder, "image.png", 30, 20));
        return window;
    }

    /// Puts the content into a stage. Only there, a control can have the focus.
    Stage show() {
        final var stage = new Stage();
        stage.setScene(this.scene);
        stage.show();
        return stage;
    }

    void layout() {
        this.root.applyCss();
        this.root.layout();
    }

    void open(final Path... files) {
        this.viewModel.open(List.of(files), failures -> {
            throw new AssertionError(failures);
        });
        layout();
    }

    MainViewModel viewModel() {
        return this.viewModel;
    }

    /// The list of steps of the image in the front.
    ChainViewModel chain() {
        return this.viewModel.getChain();
    }

    /// The image in the front.
    ImageViewModel image() {
        return this.viewModel.selectedProperty().get();
    }

    Scene scene() {
        return this.scene;
    }

    Parent root() {
        return this.root;
    }

    Node lookup(final String selector) {
        return this.root.lookup(selector);
    }

    ImagePane pane() {
        return (ImagePane) lookup(".image-pane");
    }

    NumberField[] matrixFields() {
        return this.root.lookupAll(".matrix-grid > .number-field").toArray(NumberField[]::new);
    }

    TreeCell<?> presetCell(final String name) {
        return this.root.lookupAll(".library .tree-cell").stream().map(cell -> (TreeCell<?>) cell)
                .filter(cell -> name.equals(cell.getText())).findFirst().orElseThrow();
    }

    List<String> stepTypes() {
        return image().getChain().chain().steps().stream().map(step -> step.getClass().getSimpleName()).toList();
    }

    String labelText(final String id) {
        return ((Label) lookup("#" + id)).getText();
    }

    MenuItem menuItem(final String text) {
        return ((MenuBar) lookup("#menuBar")).getMenus().stream()
                .flatMap(menu -> menu.getItems().stream())
                .filter(item -> text.equals(item.getText()))
                .findFirst().orElseThrow();
    }

    /// Sends an event of the mouse to the image pane.
    void mouse(final EventType<MouseEvent> type, final double x, final double y) {
        Events.mouse(pane(), type, x, y);
    }

    /// Moves the pointer to the center of the image pane.
    void movePointerToCenter() {
        mouse(MouseEvent.MOUSE_MOVED, pane().getWidth() / 2, pane().getHeight() / 2);
    }
}
