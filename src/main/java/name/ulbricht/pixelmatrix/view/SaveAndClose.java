package name.ulbricht.pixelmatrix.view;

import java.util.HashMap;
import java.util.Map;

import javafx.scene.control.Alert.AlertType;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;

/// Saves and closes images and closes the window. The user is asked before changes are lost.
final class SaveAndClose {

    private static final Runnable NOTHING = () -> { };

    private final MainViewModel viewModel;
    private final Dialogs dialogs;
    private final Runnable hideWindow;

    /// Creates the commands.
    ///
    /// @param viewModel  the state of the main window
    /// @param dialogs    asks the user
    /// @param hideWindow closes the window without asking
    SaveAndClose(final MainViewModel viewModel, final Dialogs dialogs, final Runnable hideWindow) {
        this.viewModel = viewModel;
        this.dialogs = dialogs;
        this.hideWindow = hideWindow;
    }

    /// Saves an image. The first time, the user selects a file, so that the original is not overwritten by accident.
    void save(final ImageViewModel image) {
        save(image, NOTHING);
    }

    /// Saves an image in a file the user selects.
    void saveAs(final ImageViewModel image) {
        saveAs(image, NOTHING);
    }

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

    /// Closes an image after asking about its changes.
    void close(final ImageViewModel image) {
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

    /// Closes the window after asking about the changes of all images, one after the other.
    void closeWindow() {
        closeWindow(new HashMap<>());
    }

    /// Continues closing the window.
    ///
    /// @param discarded the chains the user does not want to save
    private void closeWindow(final Map<ImageViewModel, Chain> discarded) {
        final var unsaved = this.viewModel.getModifiedImages().stream()
                .filter(image -> !image.getChain().chain().equals(discarded.get(image))).findFirst();
        if (unsaved.isPresent()) {
            final var image = unsaved.get();
            askUnsaved(image, () -> closeWindow(discarded), () -> {
                discarded.put(image, image.getChain().chain());
                closeWindow(discarded);
            });
        } else if (this.viewModel.isSaving()) {
            // images may be changed until then
            this.viewModel.afterSaving(() -> closeWindow(discarded));
        } else {
            this.hideWindow.run();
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
            case CANCEL -> NOTHING;
        };
        reaction.run();
    }
}
