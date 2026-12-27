package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextInputDialog;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.image.ImageFormat;

/// The dialogs of the controllers.
final class Dialogs {

    /// The patterns for all files; on Linux, the first one leaves out names without extension.
    static final List<String> ALL_FILES = List.of("*.*", "*");

    private static final int MAX_TEXT_WIDTH = 480;

    /// The answer to the question about unsaved changes.
    enum Unsaved {
        SAVE,
        DISCARD,
        CANCEL
    }

    /// The last scene of the owner; its area may be hidden before a message appears.
    private Scene scene;

    /// Creates the dialogs of a controller.
    ///
    /// @param owner a node of the window they belong to
    Dialogs(final Node owner) {
        owner.sceneProperty().subscribe(current -> {
            if (current != null) {
                this.scene = current;
            }
        });
    }

    /// Shows a message without waiting for the user.
    void show(final AlertType type, final String title, final String header, final String text) {
        prepare(new Alert(type, text), title, header).show();
    }

    private <T extends Dialog<?>> T prepare(final T dialog, final String title, final String header) {
        dialog.initOwner(this.scene.getWindow());
        // the dialog takes over the style sheets of its owner, but not the color scheme
        dialog.getDialogPane().getScene().getPreferences()
                .setColorScheme(this.scene.getPreferences().getColorScheme());
        dialog.setTitle(title);
        dialog.setHeaderText(header);
        dialog.getDialogPane().setPrefWidth(MAX_TEXT_WIDTH);
        return dialog;
    }

    /// Shows the dialog about the application without waiting for the user.
    void showAbout(final AboutViewModel viewModel) {
        final var dialog = new Dialog<Void>();
        dialog.setDialogPane(new AboutPane(viewModel));
        prepare(dialog, Messages.format("about.title"), null).show();
    }

    /// Asks a question whose only other answer is to cancel.
    boolean confirm(final String title, final String header, final String text, final String action) {
        final var confirmed = new ButtonType(action, ButtonData.OK_DONE);
        return prepare(new Alert(AlertType.CONFIRMATION, text, confirmed, ButtonType.CANCEL), title, header)
                .showAndWait().filter(confirmed::equals).isPresent();
    }

    /// Asks what to do with the changes of an image that is about to be closed.
    Unsaved askUnsaved(final String name) {
        final var save = new ButtonType(Messages.format("unsaved.save"), ButtonData.YES);
        final var discard = new ButtonType(Messages.format("unsaved.discard"), ButtonData.NO);
        final var answer = prepare(new Alert(AlertType.CONFIRMATION, Messages.format("unsaved.text"), save, discard,
                ButtonType.CANCEL), Messages.format("unsaved.title"), Messages.format("unsaved.header", name))
                .showAndWait().orElse(ButtonType.CANCEL);
        if (answer == save) {
            return Unsaved.SAVE;
        }
        return answer == discard ? Unsaved.DISCARD : Unsaved.CANCEL;
    }

    /// Asks for the name of a preset.
    ///
    /// @return the name without spaces around it, or empty
    Optional<String> askPresetName() {
        final var dialog = prepare(new TextInputDialog(), Messages.format("library.save.title"), null);
        dialog.setContentText(Messages.format("library.save.name"));
        dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty()
                .bind(dialog.getEditor().textProperty().map(String::isBlank));
        return dialog.showAndWait().map(String::strip).filter(name -> !name.isEmpty());
    }

    /// Creates a dialog for files that starts in a folder.
    FileChooser createFileChooser(final String title, final Optional<Path> folder, final ExtensionFilter... filters) {
        final var chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.getExtensionFilters().setAll(filters);
        folder.map(Path::toFile).ifPresent(chooser::setInitialDirectory);
        return chooser;
    }

    /// Asks where and how to save an image.
    ///
    /// @return the target, or empty if the user cancels
    Optional<SaveTarget> askSaveTarget(final ImageViewModel image, final Optional<Path> folder) {
        final var filters = Arrays.stream(ImageFormat.values()).map(Dialogs::createFilter).toList();
        final var chooser = createFileChooser(Messages.format("save.title"), folder,
                filters.toArray(ExtensionFilter[]::new));
        chooser.setSelectedExtensionFilter(filters.get(image.getSuggestedFormat().ordinal()));
        chooser.setInitialFileName(image.getSuggestedFileName());
        final var selected = chooser.showSaveDialog(this.scene.getWindow());
        if (selected == null) {
            return Optional.empty();
        }
        final var format = ImageFormat.of(selected.toPath());
        if (format.isPresent()) {
            return askOptions(image, selected.toPath(), format.get());
        }
        final var index = Math.max(0, filters.indexOf(chooser.getSelectedExtensionFilter()));
        return askTargetWithExtension(image, selected.toPath(), ImageFormat.values()[index]);
    }

    /// Adds the extension of a format to the name of the selected file.
    private Optional<SaveTarget> askTargetWithExtension(final ImageViewModel image, final Path selected,
            final ImageFormat format) {
        final var file = withExtension(selected, format.extensions().getFirst());
        // the system has only asked about the name without extension
        final var allowed = !file.toFile().exists() || confirmReplace(file.getFileName().toString());
        return allowed ? askOptions(image, file, format) : Optional.empty();
    }

    /// Asks whether an existing file or preset may be replaced.
    boolean confirmReplace(final String name) {
        return confirm(Messages.format("replace.title"), Messages.format("replace.header", name),
                Messages.format("replace.text"), Messages.format("replace.action"));
    }

    private static ExtensionFilter createFilter(final ImageFormat format) {
        return new ExtensionFilter(Messages.format("save.format." + format), patterns(format.extensions()));
    }

    static List<String> patterns(final List<String> extensions) {
        return extensions.stream().map(extension -> "*." + extension).toList();
    }

    /// The patterns for opening files; file dialogs on Linux distinguish upper and lower case.
    static List<String> anyCasePatterns(final List<String> extensions) {
        return patterns(extensions.stream()
                .flatMap(extension -> Stream.of(extension, extension.toUpperCase(Locale.ROOT))).toList());
    }

    static Path withExtension(final Path file, final String extension) {
        return file.resolveSibling(file.getFileName() + "." + extension);
    }

    private Optional<SaveTarget> askOptions(final ImageViewModel image, final Path file, final ImageFormat format) {
        final var quality = image.getSaveTarget().map(SaveTarget::quality).orElse(SaveTarget.DEFAULT_QUALITY);
        return switch (format) {
            case JPEG -> askQuality(quality).map(value -> new SaveTarget(file, format, value));
            case GIF, WBMP -> confirm(Messages.format("save.title"), Messages.format("save.notice.header"),
                    Messages.format("save.notice." + format), Messages.format("save.action"))
                    ? Optional.of(new SaveTarget(file, format, quality)) : Optional.empty();
            case PNG, TIFF, BMP -> Optional.of(new SaveTarget(file, format, quality));
        };
    }

    Optional<Double> askQuality(final double initial) {
        final var content = new QualityPane(initial);
        final var dialog = prepare(new Dialog<Double>(), Messages.format("save.title"),
                Messages.format("save.quality.header"));
        final var save = new ButtonType(Messages.format("save.action"), ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().setAll(save, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == save ? content.getQuality() : null);
        return dialog.showAndWait();
    }
}
