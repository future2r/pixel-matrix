package name.ulbricht.pixelmatrix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;

import org.junit.jupiter.api.Test;

class MessagesTest {

    @Test
    void bothLanguagesHaveTheSameTextsAndPlaceholders() throws IOException {
        final var english = read("messages.properties");
        final var german = read("messages_de.properties");
        assertEquals(english.stringPropertyNames(), german.stringPropertyNames());
        for (final var key : english.stringPropertyNames()) {
            assertEquals(placeholders(english.getProperty(key)), placeholders(german.getProperty(key)), key);
        }
    }

    @Test
    void theLanguageFollowsTheLocale() {
        final var before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("Datei", Messages.format("menu.file"));
            assertEquals("3 Bilder werden geöffnet…", Messages.format("status.loading", 3));
            Locale.setDefault(Locale.FRANCE);
            assertEquals("File", Messages.format("menu.file"));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void failuresOfTheFileSystemAreDescribedWithoutPath() {
        assertEquals("no permission", Messages.describe(new AccessDeniedException("x.tmp")));
        assertEquals("file or folder not found", Messages.describe(new NoSuchFileException("x.tmp")));
        assertEquals("disk full", Messages.describe(new FileSystemException("x.tmp", null, "disk full")));
        assertEquals("error of the file system: FileAlreadyExistsException",
                Messages.describe(new FileAlreadyExistsException("x.tmp")));
        assertEquals("broken", Messages.describe(new IOException("broken")));
        assertEquals("EOFException", Messages.describe(new EOFException()));
    }

    private static Properties read(final String file) throws IOException {
        final var properties = new Properties();
        try (var input = new InputStreamReader(Messages.class.getResourceAsStream("i18n/" + file),
                StandardCharsets.UTF_8)) {
            properties.load(input);
        }
        return properties;
    }

    /// The kinds of the placeholders in the order of their numbers; the languages may use another order in the text.
    private static String placeholders(final String text) {
        return Arrays.stream(new MessageFormat(text, Locale.ROOT).getFormatsByArgumentIndex())
                .map(format -> format == null ? "-" : format.getClass().getSimpleName()).toList().toString();
    }
}
