package name.ulbricht.pixelmatrix.settings;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.prefs.Preferences;

import name.ulbricht.pixelmatrix.engine.EngineType;

/// The stored settings of the user.
public final class Settings {

    /// The largest number of files that are remembered.
    public static final int MAX_RECENT_FILES = 10;

    private static final String NODE = "name/ulbricht/pixel-matrix";
    private static final String LAST_FOLDER = "lastFolder";
    private static final String RECENT_FILE = "recentFile";
    private static final String WINDOW_X = "window.x";
    private static final String WINDOW_Y = "window.y";
    private static final String WINDOW_WIDTH = "window.width";
    private static final String WINDOW_HEIGHT = "window.height";
    private static final String WINDOW_MAXIMIZED = "window.maximized";
    private static final String WIDTH = ".width";
    private static final String VISIBLE = ".visible";
    private static final String GRID_VISIBLE = "grid.visible";
    private static final String APPEARANCE = "appearance";
    private static final String ENGINE = "engine";

    /// The areas at the sides of the main window.
    public enum Side {

        /// The presets, on the left.
        LIBRARY("library"),

        /// The chain, the editor and the lens, on the right.
        LABORATORY("laboratory");

        private final String key;

        Side(final String key) {
            this.key = key;
        }
    }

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

    /// {@return the place of the main window, or empty before the first start has ended}
    public Optional<WindowBounds> getWindowBounds() {
        final var bounds = new WindowBounds(number(WINDOW_X), number(WINDOW_Y), number(WINDOW_WIDTH),
                number(WINDOW_HEIGHT), this.preferences.getBoolean(WINDOW_MAXIMIZED, false));
        return Double.isFinite(bounds.x() + bounds.y()) && bounds.width() > 0 && bounds.height() > 0
                ? Optional.of(bounds) : Optional.empty();
    }

    /// Remembers the place of the main window.
    ///
    /// @param bounds the place
    public void setWindowBounds(final WindowBounds bounds) {
        this.preferences.putDouble(WINDOW_X, bounds.x());
        this.preferences.putDouble(WINDOW_Y, bounds.y());
        this.preferences.putDouble(WINDOW_WIDTH, bounds.width());
        this.preferences.putDouble(WINDOW_HEIGHT, bounds.height());
        this.preferences.putBoolean(WINDOW_MAXIMIZED, bounds.maximized());
    }

    /// {@return the width of an area at the side of the window, or empty if it has never been changed}
    ///
    /// @param side the area
    public OptionalDouble getWidth(final Side side) {
        final var width = number(side.key + WIDTH);
        return width > 0 && Double.isFinite(width) ? OptionalDouble.of(width) : OptionalDouble.empty();
    }

    /// Remembers the width of an area at the side of the window.
    ///
    /// @param side  the area
    /// @param width the width
    public void setWidth(final Side side, final double width) {
        this.preferences.putDouble(side.key + WIDTH, width);
    }

    /// {@return whether an area at the side of the window is shown}
    ///
    /// @param side the area
    public boolean isVisible(final Side side) {
        return this.preferences.getBoolean(side.key + VISIBLE, true);
    }

    /// Remembers whether an area at the side of the window is shown.
    ///
    /// @param side    the area
    /// @param visible whether it is shown
    public void setVisible(final Side side, final boolean visible) {
        this.preferences.putBoolean(side.key + VISIBLE, visible);
    }

    /// {@return whether lines separate the pixels at a large zoom}
    public boolean isGridVisible() {
        return this.preferences.getBoolean(GRID_VISIBLE, true);
    }

    /// Remembers whether lines separate the pixels at a large zoom.
    ///
    /// @param visible whether they do
    public void setGridVisible(final boolean visible) {
        this.preferences.putBoolean(GRID_VISIBLE, visible);
    }

    /// {@return the color scheme}
    public Appearance getAppearance() {
        return constant(APPEARANCE, Appearance.values()).orElse(Appearance.SYSTEM);
    }

    /// Remembers the color scheme.
    ///
    /// @param appearance the color scheme
    public void setAppearance(final Appearance appearance) {
        this.preferences.put(APPEARANCE, appearance.name());
    }

    /// {@return the engine, or the preferred one if none was selected or the selected one is not available}
    public EngineType getEngineType() {
        return constant(ENGINE, EngineType.values()).filter(EngineType::isAvailable)
                .orElseGet(EngineType::preferred);
    }

    /// Remembers the engine.
    ///
    /// @param type the engine
    public void setEngineType(final EngineType type) {
        this.preferences.put(ENGINE, type.name());
    }

    private double number(final String key) {
        return this.preferences.getDouble(key, Double.NaN);
    }

    private <E extends Enum<E>> Optional<E> constant(final String key, final E[] values) {
        final var name = this.preferences.get(key, "");
        return Arrays.stream(values).filter(value -> value.name().equals(name)).findFirst();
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
