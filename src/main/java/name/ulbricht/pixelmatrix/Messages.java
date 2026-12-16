package name.ulbricht.pixelmatrix;

import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import java.text.MessageFormat;
import java.util.Objects;
import java.util.ResourceBundle;

/// Gives access to the localized texts of the application in the default locale.
public final class Messages {

    private static final String BUNDLE_NAME = "name.ulbricht.pixelmatrix.i18n.messages";

    private Messages() {
    }

    /// {@return all texts for the default locale}
    ///
    /// FXML files use them through the `%key` syntax.
    public static ResourceBundle getBundle() {
        return ResourceBundle.getBundle(BUNDLE_NAME);
    }

    /// {@return a localized text with its arguments filled in}
    ///
    /// @param key       the key of the text
    /// @param arguments the values for the placeholders of the text
    public static String format(final String key, final Object... arguments) {
        return new MessageFormat(getBundle().getString(key)).format(arguments);
    }

    /// {@return the reason of a failure: the message of the exception, or its type if it has none}
    ///
    /// The messages of the file system begin with a path, which may be that of a temporary file. They are replaced.
    ///
    /// @param exception the exception
    public static String describe(final Throwable exception) {
        final var type = exception.getClass().getSimpleName();
        return switch (exception) {
            case AccessDeniedException _ -> format("file.error.denied");
            case NoSuchFileException _ -> format("file.error.missing");
            case final FileSystemException e ->
                e.getReason() == null ? format("file.error.other", type) : e.getReason();
            default -> Objects.requireNonNullElse(exception.getMessage(), type);
        };
    }
}
