package name.ulbricht.pixelmatrix.settings;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;

/// The stored settings of the user.
public final class Settings {

    /// The largest number of files that are remembered.
    public static final int MAX_RECENT_FILES = 10;

    private static final String NODE = "name/ulbricht/pixel-matrix";
    private static final String LAST_FOLDER = "lastFolder";
    private static final String RECENT_FILE = "recentFile";

    private final Preferences preferences = Preferences.userRoot().node(NODE);

    /// Opens the settings of the user.
    public Settings() {
        // the node is created if it does not exist
    }

    /// {@return the folder used last in a file dialog}
    public Optional<Path> getLastFolder() {
        return path(LAST_FOLDER);
    }

    /// Remembers the folder used last in a file dialog.
    ///
    /// @param folder the folder
    public void setLastFolder(final Path folder) {
        put(LAST_FOLDER, folder);
    }

    /// {@return the files opened last, the newest one first}
    public List<Path> getRecentFiles() {
        final var files = new ArrayList<Path>();
        for (var i = 0; i < MAX_RECENT_FILES; i++) {
            path(RECENT_FILE + i).ifPresent(files::add);
        }
        return List.copyOf(files);
    }

    /// Remembers the files opened last.
    ///
    /// @param files the files, the newest one first
    public void setRecentFiles(final List<Path> files) {
        for (var i = 0; i < MAX_RECENT_FILES; i++) {
            if (i < files.size()) {
                put(RECENT_FILE + i, files.get(i));
            } else {
                this.preferences.remove(RECENT_FILE + i);
            }
        }
    }

    private void put(final String key, final Path path) {
        final var text = path.toString();
        if (text.length() <= Preferences.MAX_VALUE_LENGTH) {
            this.preferences.put(key, text);
        }
    }

    private Optional<Path> path(final String key) {
        final var text = this.preferences.get(key, "");
        try {
            return text.isEmpty() ? Optional.empty() : Optional.of(Path.of(text));
        } catch (InvalidPathException _) {
            return Optional.empty();
        }
    }
}
