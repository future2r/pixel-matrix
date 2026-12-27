package name.ulbricht.pixelmatrix.view;

import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.input.MouseEvent;

import name.ulbricht.pixelmatrix.settings.Settings.Side;

/// The areas at the sides of the main window: they can be hidden and keep the widths the user gives them.
final class SidePanes {

    private static final double DEFAULT_LIBRARY_WIDTH = 280;
    private static final double DEFAULT_LABORATORY_WIDTH = 345;

    private final MainViewModel viewModel;
    private final SplitPane splitPane;
    private final Node libraryPane;
    private final Node laboratoryPane;

    private SidePanes(final MainViewModel viewModel, final SplitPane splitPane, final Node libraryPane,
            final Node laboratoryPane) {
        this.viewModel = viewModel;
        this.splitPane = splitPane;
        this.libraryPane = libraryPane;
        this.laboratoryPane = laboratoryPane;
    }

    /// Lets the areas follow the state of the main window.
    ///
    /// @param viewModel      the state of the main window
    /// @param splitPane      contains the areas while they are visible
    /// @param libraryPane    the area on the left
    /// @param laboratoryPane the area on the right
    static void install(final MainViewModel viewModel, final SplitPane splitPane, final Node libraryPane,
            final Node laboratoryPane) {
        new SidePanes(viewModel, splitPane, libraryPane, laboratoryPane).install();
    }

    private void install() {
        final var items = this.splitPane.getItems();
        this.viewModel.laboratoryVisibleProperty()
                .subscribe(shown -> show(this.laboratoryPane, shown, items.size()));
        this.viewModel.libraryVisibleProperty().subscribe(shown -> show(this.libraryPane, shown, 0));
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
    }

    private static boolean isDivider(final Node node) {
        return node != null && node.getStyleClass().contains("split-pane-divider");
    }

    private void show(final Node side, final boolean shown, final int index) {
        final var items = this.splitPane.getItems();
        if (!shown) {
            items.remove(side);
        } else if (!items.contains(side)) {
            items.add(index, side);
        }
        restoreWidths();
    }

    /// Gives the areas the widths they had last.
    private void restoreWidths() {
        final var total = this.splitPane.getWidth();
        final var dividers = this.splitPane.getDividers();
        if (total <= 0 || dividers.isEmpty()) {
            return;
        }
        if (isShown(this.libraryPane)) {
            final var width = this.viewModel.getWidth(Side.LIBRARY).orElse(DEFAULT_LIBRARY_WIDTH);
            dividers.getFirst().setPosition(width / total);
        }
        if (isShown(this.laboratoryPane)) {
            final var width = this.viewModel.getWidth(Side.LABORATORY).orElse(DEFAULT_LABORATORY_WIDTH);
            dividers.getLast().setPosition(1 - width / total);
        }
    }

    /// Remembers the widths including half of the dividers, like [#restoreWidths()] needs them.
    private void rememberWidths() {
        final var total = this.splitPane.getWidth();
        final var dividers = this.splitPane.getDividers();
        if (isShown(this.libraryPane)) {
            this.viewModel.setWidth(Side.LIBRARY, dividers.getFirst().getPosition() * total);
        }
        if (isShown(this.laboratoryPane)) {
            this.viewModel.setWidth(Side.LABORATORY, (1 - dividers.getLast().getPosition()) * total);
        }
    }

    private boolean isShown(final Node side) {
        return this.splitPane.getItems().contains(side);
    }
}
