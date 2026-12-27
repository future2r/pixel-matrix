package name.ulbricht.pixelmatrix.preset;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.preset.Preset.Group;
import name.ulbricht.pixelmatrix.util.AtomicFile;

/// The presets of the user: one JSON file each in a folder.
public final class PresetLibrary {

    /// The file name extension of presets.
    public static final String EXTENSION = ".json";

    private static final String FOLDER_NAME = "Pixel Matrix";
    private static final int MAX_FILE_NAME_LENGTH = 80;
    /// A preset is a few hundred bytes long; larger files are something else.
    private static final long MAX_FILE_SIZE = 1 << 20;

    private final Path folder;

    /// Creates a library. The folder is created with the first preset.
    ///
    /// @param folder the folder of the files
    public PresetLibrary(final Path folder) {
        this.folder = folder;
    }

    /// The content of the folder.
    ///
    /// @param presets the presets, sorted by name
    /// @param damaged the files that cannot be read
    public record Content(List<Preset> presets, List<DamagedFile> damaged) {
    }

    /// A file that is not a valid preset.
    ///
    /// @param file   the file
    /// @param reason what is wrong with it
    public record DamagedFile(Path file, String reason) {
    }

    /// {@return the folder for the presets of the user on this operating system}
    public static Path defaultFolder() {
        final var home = Path.of(System.getProperty("user.home"));
        final var system = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (system.contains("win")) {
            return folder("APPDATA").orElse(home.resolve("AppData").resolve("Roaming")).resolve(FOLDER_NAME);
        }
        if (system.contains("mac")) {
            return home.resolve("Library").resolve("Application Support").resolve(FOLDER_NAME);
        }
        return folder("XDG_CONFIG_HOME").orElse(home.resolve(".config")).resolve("pixel-matrix");
    }

    private static Optional<Path> folder(final String variable) {
        return Optional.ofNullable(System.getenv(variable)).filter(value -> !value.isBlank()).map(Path::of);
    }

    /// {@return all presets in the folder}
    ///
    /// @throws IOException if the folder cannot be read
    public Content load() throws IOException {
        final var presets = new ArrayList<Preset>();
        final var damaged = new ArrayList<DamagedFile>();
        for (final var file : files()) {
            try {
                final var content = read(file);
                presets.add(new Preset(content.name(), Group.OWN, content.chain(), Optional.of(file)));
            } catch (final IOException e) {
                damaged.add(new DamagedFile(file, Messages.describe(e)));
            }
        }
        presets.sort(Comparator.comparing(Preset::name, String.CASE_INSENSITIVE_ORDER));
        damaged.sort(Comparator.comparing(DamagedFile::file));
        return new Content(List.copyOf(presets), List.copyOf(damaged));
    }

    private List<Path> files() throws IOException {
        final var files = new ArrayList<Path>();
        if (Files.isDirectory(this.folder)) {
            try (var stream = Files.newDirectoryStream(this.folder, "*" + EXTENSION)) {
                stream.forEach(files::add);
            } catch (final DirectoryIteratorException e) {
                throw e.getCause();
            }
        }
        return files;
    }

    private static PresetJson.Content read(final Path file) throws IOException {
        if (Files.size(file) > MAX_FILE_SIZE) {
            throw new IOException(Messages.format("preset.error.size"));
        }
        try {
            return PresetJson.parse(Files.readString(file));
        } catch (final CharacterCodingException e) {
            throw new IOException(Messages.format("preset.error.encoding"), e);
        }
    }

    /// Saves a preset. One of the same name is replaced.
    ///
    /// @param name  the name
    /// @param chain the steps, at least one
    /// @throws IOException if the file cannot be written
    public void save(final String name, final Chain chain) throws IOException {
        final var file = find(name).flatMap(Preset::file).orElseGet(() -> newFile(name));
        Files.createDirectories(this.folder);
        write(file, name, chain);
    }

    /// {@return the preset with a name, or empty}
    ///
    /// @param name the name; upper and lower case make no difference
    /// @throws IOException if the folder cannot be read
    public Optional<Preset> find(final String name) throws IOException {
        return load().presets().stream().filter(preset -> preset.name().equalsIgnoreCase(name)).findFirst();
    }

    /// Copies a preset file into the library. If its name is used already, it gets a number.
    ///
    /// @param file the file
    /// @return the name of the new preset
    /// @throws IOException if the file is not a valid preset or cannot be copied
    public String importFile(final Path file) throws IOException {
        final var content = read(file);
        var name = content.name();
        for (var i = 2; find(name).isPresent(); i++) {
            name = content.name() + " (" + i + ")";
        }
        save(name, content.chain());
        return name;
    }

    /// Writes a preset to a file outside of the library.
    ///
    /// @param preset the preset, also a built-in one
    /// @param target the file to create or replace
    /// @throws IOException if the file cannot be written
    public static void exportFile(final Preset preset, final Path target) throws IOException {
        write(target, preset.name(), preset.chain());
    }

    /// Deletes a preset of the user.
    ///
    /// @param preset the preset; nothing happens for a built-in one
    /// @throws IOException if the file cannot be deleted
    public void delete(final Preset preset) throws IOException {
        if (preset.file().isPresent()) {
            Files.deleteIfExists(preset.file().get());
        }
    }

    private static void write(final Path file, final String name, final Chain chain) throws IOException {
        final var text = PresetJson.format(name, chain);
        AtomicFile.write(file, output -> output.write(text.getBytes(StandardCharsets.UTF_8)));
    }

    private Path newFile(final String name) {
        final var base = toFileName(name);
        var file = this.folder.resolve(base + EXTENSION);
        for (var i = 2; Files.exists(file); i++) {
            file = this.folder.resolve(base + " (" + i + ")" + EXTENSION);
        }
        return file;
    }

    /// {@return a file name for a preset, without extension, that is allowed on all operating systems}
    ///
    /// @param name the name of the preset
    public static String toFileName(final String name) {
        final var allowed = name.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
        final var shortened = allowed.substring(0, Math.min(allowed.length(), MAX_FILE_NAME_LENGTH)).strip();
        // Windows reserves these names for devices, with any extension
        return shortened.matches("(?i)|con|prn|aux|nul|com[0-9]|lpt[0-9]") ? shortened + "_" : shortened;
    }
}
