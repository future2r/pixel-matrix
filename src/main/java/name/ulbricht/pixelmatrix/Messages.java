package name.ulbricht.pixelmatrix;

import java.text.MessageFormat;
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
}
