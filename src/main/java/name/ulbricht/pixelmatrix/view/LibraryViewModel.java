package name.ulbricht.pixelmatrix.view;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.preset.BuiltInPresets;
import name.ulbricht.pixelmatrix.preset.Preset;
import name.ulbricht.pixelmatrix.preset.Preset.Group;
import name.ulbricht.pixelmatrix.preset.PresetLibrary;
import name.ulbricht.pixelmatrix.preset.PresetLibrary.DamagedFile;

/// The view model of the library of presets.
final class LibraryViewModel {

    private final ObservableValue<ImageViewModel> image;
    private final ChainViewModel chain;
    private final PresetLibrary library;
    private final Threads threads;
    private final RunningSaves saves;
    private final Thumbnails thumbnails;
    private final List<Entry> builtIn = BuiltInPresets.all().stream().map(Entry::new).toList();
    private final StringProperty search = new SimpleStringProperty(this, "search", "");
    private final ReadOnlyObjectWrapper<List<Section>> sections =
            new ReadOnlyObjectWrapper<>(this, "sections", List.of());
    private final ObjectProperty<Preset> selected = new SimpleObjectProperty<>(this, "selected");
    private List<Entry> own = List.of();
    private List<DamagedFile> damaged = List.of();
    /// The preset that is being dragged, or `null`.
    private Preset dragged;

    /// A heading with its presets or notes.
    record Section(String text, List<Item> items) implements Item {
    }

    /// A row of the library.
    sealed interface Item {

        /// The text for the user.
        String text();
    }

    /// A file that could not be read.
    record Note(String text) implements Item {
    }

    /// A preset with its thumbnail.
    static final class Entry implements Item {

        private final Preset preset;
        private final ReadOnlyObjectWrapper<PixelImage> thumbnail = new ReadOnlyObjectWrapper<>(this, "thumbnail");

        Entry(final Preset preset) {
            this.preset = preset;
        }

        Preset preset() {
            return this.preset;
        }

        @Override
        public String text() {
            return this.preset.name();
        }

        /// The current image with the effect of the preset, `null` until it is calculated.
        ReadOnlyObjectProperty<PixelImage> thumbnailProperty() {
            return this.thumbnail.getReadOnlyProperty();
        }

        void setThumbnail(final PixelImage newThumbnail) {
            this.thumbnail.set(newThumbnail);
        }
    }

    /// Creates a view model and reads the presets of the user in the background.
    ///
    /// @param image   the image in the front
    /// @param chain   receives the presets
    /// @param library the presets of the user
    /// @param threads where the work is done
    /// @param saves   counts the files that are being written
    LibraryViewModel(final ObservableValue<ImageViewModel> image, final ChainViewModel chain,
            final PresetLibrary library, final Threads threads, final RunningSaves saves) {
        this.image = image;
        this.chain = chain;
        this.library = library;
        this.threads = threads;
        this.saves = saves;
        this.thumbnails = new Thumbnails(threads);
        this.search.subscribe(_ -> filter());
        image.subscribe(_ -> refreshThumbnails());
        this.threads.library().execute(() -> load(_ -> { }));
    }

    /// The text in the search field; only presets that contain all of its words are listed.
    StringProperty searchProperty() {
        return this.search;
    }

    /// The headings with their rows, without empty ones.
    ReadOnlyObjectProperty<List<Section>> sectionsProperty() {
        return this.sections.getReadOnlyProperty();
    }

    /// The selected preset, or `null`.
    ObjectProperty<Preset> selectedProperty() {
        return this.selected;
    }

    private void filter() {
        final var words = this.search.get().strip().toLowerCase(Locale.getDefault()).split("\\s+");
        final var found = Stream.concat(this.builtIn.stream(), this.own.stream())
                .filter(entry -> Arrays.stream(words)
                        .allMatch(entry.text().toLowerCase(Locale.getDefault())::contains))
                .toList();
        final var shown = new ArrayList<Section>();
        for (final var group : Group.values()) {
            final var items = found.stream().filter(entry -> entry.preset().group() == group)
                    .map(Item.class::cast).toList();
            if (!items.isEmpty()) {
                shown.add(new Section(Messages.format("library.group." + group), items));
            }
        }
        if (!this.damaged.isEmpty()) {
            final var notes = this.damaged.stream().map(LibraryViewModel::describe).toList();
            shown.add(new Section(Messages.format("library.damaged"), notes));
        }
        this.sections.set(List.copyOf(shown));
    }

    private static Item describe(final DamagedFile file) {
        return new Note(Messages.format("library.failed", file.file().getFileName(), file.reason()));
    }

    private void refreshThumbnails() {
        final var current = this.image.getValue();
        if (this.thumbnails.changeImage(current == null ? null : current.getOriginal())) {
            this.thumbnails.calculate(this.builtIn);
            this.thumbnails.calculate(this.own);
        }
    }

    /// Adds a preset to the chain of the image in the front, below the selected step.
    ///
    /// @param preset the preset
    void add(final Preset preset) {
        this.chain.add(preset.chain());
    }

    /// The preset that is being dragged, or empty.
    Optional<Preset> getDragged() {
        return Optional.ofNullable(this.dragged);
    }

    void setDragged(final Preset preset) {
        this.dragged = preset;
    }

    /// The selected step of the image in the front as a chain of its own, without a step empty.
    Chain selectedStep() {
        final var current = this.image.getValue();
        return current == null ? Chain.EMPTY
                : current.getChain().selectedStep().map(step -> new Chain(step)).orElse(Chain.EMPTY);
    }

    /// The chain of the image in the front.
    Chain wholeChain() {
        final var current = this.image.getValue();
        return current == null ? Chain.EMPTY : current.getChain().chain();
    }

    /// Whether the user has a preset with this name.
    boolean isUsed(final String name) {
        return this.own.stream().anyMatch(entry -> entry.text().equalsIgnoreCase(name.strip()));
    }

    /// Saves steps as a preset of the user. One of the same name is replaced.
    ///
    /// @param name      the name, not blank
    /// @param steps     the steps, at least one
    /// @param onFailure receives the message if that fails
    void save(final String name, final Chain steps, final Consumer<String> onFailure) {
        run(() -> this.library.save(name.strip(), steps), onFailure);
    }

    /// Copies preset files into the library.
    ///
    /// @param files     the files
    /// @param onFailure receives a message for each file that is not a valid preset, in one text
    void importFiles(final List<Path> files, final Consumer<String> onFailure) {
        run(() -> {
            final var failures = new ArrayList<String>();
            for (final var file : files) {
                try {
                    this.library.importFile(file);
                } catch (final IOException e) {
                    failures.add(Messages.format("library.failed", file.getFileName(), Messages.describe(e)));
                }
            }
            if (!failures.isEmpty()) {
                throw new IOException(String.join("\n", failures));
            }
        }, onFailure);
    }

    /// Writes a preset to a file.
    ///
    /// @param preset    the preset
    /// @param file      the file to create or replace
    /// @param onFailure receives the message if that fails
    void exportFile(final Preset preset, final Path file, final Consumer<String> onFailure) {
        run(() -> PresetLibrary.exportFile(preset, file), onFailure);
    }

    /// Deletes a preset of the user.
    ///
    /// @param preset    the preset
    /// @param onFailure receives the message if that fails
    void delete(final Preset preset, final Consumer<String> onFailure) {
        run(() -> this.library.delete(preset), onFailure);
    }

    private interface Action {

        void run() throws IOException;
    }

    /// Changes files in the background and then reads the presets again.
    private void run(final Action action, final Consumer<String> onFailure) {
        this.saves.start();
        this.threads.library().execute(() -> {
            Runnable report = () -> { };
            var successful = false;
            try {
                action.run();
                successful = true;
            } catch (final IOException | RuntimeException e) {
                // a name may contain characters that the file system does not know, which is no IOException
                report = () -> onFailure.accept(Messages.describe(e));
            } finally {
                finish(successful, report);
            }
            load(onFailure);
        });
    }

    private void finish(final boolean successful, final Runnable report) {
        this.threads.userInterface().execute(() -> this.saves.finish(successful, report));
    }

    private void load(final Consumer<String> onFailure) {
        try {
            final var content = this.library.load();
            this.threads.userInterface().execute(() -> show(content));
        } catch (final IOException e) {
            this.threads.userInterface().execute(() -> onFailure.accept(Messages.describe(e)));
        }
    }

    private void show(final PresetLibrary.Content content) {
        this.own = content.presets().stream().map(Entry::new).toList();
        this.damaged = content.damaged();
        filter();
        this.thumbnails.calculate(this.own);
    }
}
