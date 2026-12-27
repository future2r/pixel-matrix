package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.preset.BuiltInPresets;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Entry;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Item;
import name.ulbricht.pixelmatrix.view.LibraryViewModel.Section;

class LibraryViewModelTest {

    private final List<String> failures = new ArrayList<>();
    @TempDir
    private Path folder;
    private MainViewModel main;
    private LibraryViewModel library;

    @BeforeEach
    void createViewModel() {
        InMemoryPreferencesFactory.reset();
        this.main = TestModels.create(this.folder);
        this.library = this.main.getLibrary();
    }

    @Test
    void presetsAreGroupedAndSearched() {
        assertEquals(List.of("Convolution", "Edges", "Color", "Chains"), titles());
        this.library.searchProperty().set(" BLUR  5 ");
        assertEquals(List.of("Convolution"), titles());
        assertEquals(List.of("Gaussian blur 5 × 5"), names("Convolution"));
        this.library.searchProperty().set("nothing like this");
        assertEquals(List.of(), titles());
        this.library.searchProperty().set("");
        assertEquals(4, titles().size());
    }

    @Test
    void thumbnailsShowTheSampleOrTheImage() {
        final var sample = entry("Invert").thumbnailProperty().get();
        assertEquals(128, sample.width());
        assertEquals(85, sample.height());

        this.main.paste(PixelImage.create(400, 800, pixels -> Arrays.fill(pixels, 0xFF102030)));
        final var thumbnail = entry("Invert").thumbnailProperty().get();
        assertEquals(64, thumbnail.width());
        assertEquals(128, thumbnail.height());
        assertEquals(0xFFEFDFCF, thumbnail.argb(10, 10));
        this.main.close(this.main.selectedProperty().get());
        assertEquals(128, entry("Invert").thumbnailProperty().get().width());
    }

    @Test
    void thumbnailsOfTransparentImagesAreCalculatedWithoutTheCheckerboard() {
        for (final var size : List.of(100, 400)) {
            this.main.paste(PixelImage.create(size, size, pixels -> Arrays.fill(pixels, 0x80000000)));
            final var thumbnail = entry("Invert").thumbnailProperty().get();
            // half white over the light and the dark fields
            assertEquals(0xFFFFFFFF, thumbnail.argb(0, 0));
            assertEquals(0xFFE6E6E6, thumbnail.argb(8, 0));
        }
    }

    @Test
    void failuresDoNotNameTemporaryFiles() {
        this.library.exportFile(entry("Invert").preset(), this.folder.resolve("missing").resolve("a.json"),
                this.failures::add);
        assertEquals(List.of("file or folder not found"), this.failures);
    }

    @Test
    void onlyTheNewestImageGetsThumbnails() {
        final var tasks = new ArrayList<Runnable>();
        final var delayed = TestModels.create(this.folder, Runnable::run, Runnable::run, tasks::add);
        delayed.paste(PixelImage.create(10, 10, _ -> { }));
        delayed.paste(PixelImage.create(20, 20, pixels -> Arrays.fill(pixels, 0xFFFFFFFF)));
        // tasks may add more of them
        while (!tasks.isEmpty()) {
            tasks.removeFirst().run();
        }
        final var first = (Entry) delayed.getLibrary().sectionsProperty().get().getFirst().items().getFirst();
        assertEquals(20, first.thumbnailProperty().get().width());
    }

    @Test
    void aChainIsAddedAsOneChange() {
        final var pencil = TestModels.preset("Pencil drawing");
        this.library.add(pencil);
        this.main.paste(PixelImage.create(10, 10, _ -> { }));
        this.library.add(entry("Sepia").preset());
        this.library.add(entry("Invert").preset());
        this.main.getChain().select(0);
        this.library.add(pencil);
        assertEquals(6, this.library.wholeChain().steps().size());
        assertEquals(4, this.main.getChain().selectedProperty().get());
        assertEquals(pencil.chain().steps(), this.library.wholeChain().steps().subList(1, 5));
        this.main.undo();
        assertEquals(2, this.library.wholeChain().steps().size());

        this.main.getChain().insert(0, pencil.chain());
        assertEquals(pencil.chain().steps(), this.library.wholeChain().steps().subList(0, 4));
        assertEquals(3, this.main.getChain().selectedProperty().get());
    }

    @Test
    void theWholeChainOrAStepIsSaved() {
        assertEquals(Chain.EMPTY, this.library.selectedStep());
        saveOwnPresets();
        assertEquals(List.of("Mine", "Step"), names("Own presets"));
        assertTrue(this.library.isUsed("mine "));
        assertNotNull(entry("Mine").thumbnailProperty().get());
        final var steps = entry("Step").preset().chain().steps();
        assertEquals(1, steps.size());
        assertTrue(steps.getFirst() instanceof ColorTransform);
        assertEquals(List.of(), this.failures);
    }

    @Test
    void exportedPresetsCanBeImportedAgain() throws IOException {
        saveOwnPresets();
        final var exported = this.folder.resolve("exported.json");
        this.library.exportFile(entry("Mine").preset(), exported, this.failures::add);
        this.library.delete(entry("Mine").preset(), this.failures::add);
        assertFalse(this.library.isUsed("Mine"));
        assertEquals(List.of(), this.failures);

        // a damaged file does not stop the others
        final var damaged = Files.writeString(this.folder.resolve("damaged.json"), "{}");
        this.library.importFiles(List.of(damaged, exported), this.failures::add);
        assertEquals(List.of("damaged.json: \"format\" is not a number"), this.failures);
        assertEquals(List.of("Mine", "Step"), names("Own presets"));
    }

    @Test
    void damagedFilesAreListed() throws IOException {
        saveOwnPresets();
        Files.writeString(this.folder.resolve("presets").resolve("bad.json"), "{}");
        // every change reads the folder again
        this.library.delete(entry("Step").preset(), this.failures::add);
        assertEquals(List.of("bad.json: \"format\" is not a number"), names("Damaged files"));
        assertNotEquals(List.of(), names("Own presets"));
    }

    @Test
    void unexpectedFailuresAreReported() {
        // there is no other way to cause one
        this.library.save("Broken", null, this.failures::add);
        assertEquals(1, this.failures.size());
        assertFalse(this.main.isSaving());
        assertEquals(4, titles().size());
    }

    @Test
    void closingWaitsForPresets() {
        final var tasks = new ArrayList<Runnable>();
        final var delayed = TestModels.create(this.folder, Runnable::run, Runnable::run, tasks::add);
        tasks.clear();
        assertFalse(delayed.isSaving());
        final var closed = new ArrayList<String>();
        final var steps = BuiltInPresets.all().getFirst().chain();
        delayed.getLibrary().save("First", steps, this.failures::add);
        delayed.afterSaving(() -> closed.add("closed"));
        assertTrue(delayed.isSaving());
        assertEquals(List.of(), closed);
        tasks.removeFirst().run();
        assertEquals(List.of("closed"), closed);
        assertFalse(delayed.isSaving());

        delayed.getLibrary().importFiles(List.of(this.folder.resolve("missing.json")), this.failures::add);
        delayed.afterSaving(() -> closed.add("not after a failure"));
        while (!tasks.isEmpty()) {
            tasks.removeFirst().run();
        }
        assertEquals(1, this.failures.size());
        assertEquals(List.of("closed"), closed);
    }

    /// Saves the preset "Mine" with a whole chain and "Step" with its last step.
    private void saveOwnPresets() {
        this.main.paste(PixelImage.create(10, 10, _ -> { }));
        this.library.add(entry("Old photo").preset());
        this.library.save(" Mine ", this.library.wholeChain(), this.failures::add);
        this.library.save("Step", this.library.selectedStep(), this.failures::add);
    }

    private List<String> titles() {
        return this.library.sectionsProperty().get().stream().map(Section::text).toList();
    }

    private List<String> names(final String title) {
        return this.library.sectionsProperty().get().stream().filter(section -> section.text().equals(title))
                .flatMap(section -> section.items().stream()).map(Item::text).toList();
    }

    private Entry entry(final String name) {
        return this.library.sectionsProperty().get().stream().flatMap(section -> section.items().stream())
                .filter(Entry.class::isInstance).map(Entry.class::cast)
                .filter(entry -> entry.text().equals(name)).findFirst().orElseThrow();
    }
}
