package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.engine.PixelImage;
import name.ulbricht.pixelmatrix.image.ImageFiles;
import name.ulbricht.pixelmatrix.image.ImageFormat;
import name.ulbricht.pixelmatrix.image.SampleImage;
import name.ulbricht.pixelmatrix.image.UnsupportedImageException;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;

class MainViewModelTest {

    private static final Chain INVERT = new Chain(
            new ColorTransform(Matrix.of(-1, 0, 0, 0, -1, 0, 0, 0, -1), 255, 255, 255));

    @TempDir
    private Path folder;
    private final List<OpenFailure> failures = new ArrayList<>();
    private final List<Optional<String>> saved = new ArrayList<>();
    private final List<String> closed = new ArrayList<>();
    private final List<Runnable> background = new ArrayList<>();
    private MainViewModel viewModel;
    private Path first;
    private Path second;
    private Path third;

    @BeforeEach
    void writeImages() throws IOException {
        InMemoryPreferencesFactory.reset();
        this.viewModel = TestModels.create(this.folder, this.background::add, Runnable::run);
        this.first = TestImages.write(this.folder, "first.png", 8, 4);
        this.second = TestImages.write(this.folder, "second.png", 4, 4);
        this.third = TestImages.write(this.folder, "third.png", 2, 4);
    }

    @Test
    void imagesAreReadInTheBackground() {
        this.viewModel.open(List.of(this.first, this.second), this.failures::addAll);
        final var loading = this.viewModel.loadingText();
        assertEquals("Opening 2 images…", loading.getValue());
        assertEquals(List.of(), this.viewModel.getImages());

        runBackground();
        assertEquals("", loading.getValue());
        assertEquals(List.of("first.png", "second.png"), names());
        assertEquals("second.png", selectedName());
        assertEquals(List.of(), this.failures);
    }

    @Test
    void anOpenFileComesToTheFront() {
        open(this.first, this.second);
        open(this.folder.resolve("other").resolve("..").resolve("first.png"));
        assertEquals(List.of("first.png", "second.png"), names());
        assertEquals("first.png", selectedName());
    }

    @Test
    void openingTheSameFileTwiceInQuickSuccession() {
        this.viewModel.open(List.of(this.first, this.first), this.failures::addAll);
        this.viewModel.open(List.of(this.first), this.failures::addAll);
        runBackground();
        assertEquals(List.of("first.png"), names());
        assertEquals("", this.viewModel.loadingText().getValue());
    }

    @Test
    void failuresDoNotStopTheOtherFiles() throws IOException {
        final var text = Files.writeString(this.folder.resolve("text.png"), "text");
        open(this.folder.resolve("missing.png"), this.first, text);
        assertEquals(List.of("first.png"), names());
        assertEquals(2, this.failures.size());
        assertInstanceOf(NoSuchFileException.class, this.failures.getFirst().cause());
        assertInstanceOf(UnsupportedImageException.class, this.failures.getLast().cause());
        assertEquals("", this.viewModel.loadingText().getValue());
    }

    @Test
    void closingSelectsTheNeighbor() {
        open(this.first, this.second, this.third);
        final var images = List.copyOf(this.viewModel.getImages());
        this.viewModel.selectedProperty().set(images.get(1));

        this.viewModel.close(images.get(0));
        assertSame(images.get(1), this.viewModel.selectedProperty().get());
        this.viewModel.close(images.get(1));
        assertSame(images.get(2), this.viewModel.selectedProperty().get());
        this.viewModel.close(images.get(2));
        assertNull(this.viewModel.selectedProperty().get());
        assertEquals(List.of(), this.viewModel.getImages());
    }

    @Test
    void aNewImageIsFittedButNotEnlarged() {
        open(this.first);
        final var image = this.viewModel.selectedProperty().get();
        image.resizeView(80, 80);
        assertEquals(1, image.getViewport().zoom());
        image.resizeView(4, 80);
        assertEquals(0.5, image.getViewport().zoom());
        image.fit();
        image.resizeView(80, 80);
        assertEquals(10, image.getViewport().zoom());
        image.zoomTo(3);
        image.resizeView(40, 40);
        assertEquals(3, image.getViewport().zoom());
    }

    @Test
    void theZoomLevelFollowsTheSelectedImage() {
        final var level = this.viewModel.zoomLevelProperty();
        level.set(2);
        open(this.first, this.second);
        assertEquals(0, level.get());
        level.set(2);
        assertEquals(4, this.viewModel.selectedProperty().get().getViewport().zoom());
        this.viewModel.zoomOut();
        assertEquals(3.2, this.viewModel.selectedProperty().get().getViewport().zoom(), 1e-9);
        this.viewModel.zoomIn();
        assertEquals(2, level.get(), 1e-9);

        this.viewModel.selectedProperty().set(this.viewModel.getImages().getFirst());
        assertEquals(0, level.get());
        assertEquals(1, this.viewModel.selectedProperty().get().getViewport().zoom());
    }

    @Test
    void theTextsDescribeTheSelectedImage() {
        final var model = this.viewModel;
        assertEquals("", model.sizeText().getValue());
        assertEquals("", model.zoomText().getValue());
        model.open(List.of(this.first), this.failures::addAll);
        assertEquals("Opening 1 image…", model.loadingText().getValue());
        runBackground();
        assertEquals("", model.loadingText().getValue());
        assertEquals("8 × 4", model.sizeText().getValue());
        assertEquals("", model.positionText().getValue());
        assertEquals("", model.colorText().getValue());

        final var image = model.selectedProperty().get();
        image.resizeView(8, 4);
        image.movePointer(4.5, 2.5);
        assertEquals("x 4, y 2", model.positionText().getValue());
        assertEquals("RGB 127 127 127", model.colorText().getValue());
    }

    @Test
    void theFolderOfTheLastFilesIsRemembered() {
        assertEquals(Optional.empty(), this.viewModel.getLastFolder());
        this.viewModel.rememberFolder(this.first);
        assertEquals(Optional.of(this.folder), this.viewModel.getLastFolder());
    }

    @Test
    void commandsWithoutImageDoNothing() {
        this.viewModel.zoomIn();
        this.viewModel.zoomOut();
        this.viewModel.fit();
        this.viewModel.showOriginalSize();
        assertNull(this.viewModel.selectedProperty().get());
    }

    @Test
    void changedImagesAreMarked() {
        final var image = openImage();
        assertEquals("first edited.png", image.getSuggestedFileName());
        assertEquals(List.of(), this.viewModel.getModifiedImages());
        this.viewModel.getChain().add(INVERT);
        assertEquals("first.png *", image.titleText().getValue());
        assertEquals(List.of(image), this.viewModel.getModifiedImages());
    }

    @Test
    void savedImagesAreUnchangedAgain() throws IOException {
        final var image = openImage();
        final var title = image.titleText();
        this.viewModel.getChain().add(INVERT);

        final var target = new SaveTarget(this.folder.resolve("result.bmp"), ImageFormat.BMP, 1);
        final var loading = this.viewModel.loadingText();
        this.viewModel.save(image, target, this.saved::add);
        assertEquals("Saving…", loading.getValue());
        // later changes are not part of the saved image
        this.viewModel.getChain().addColor();
        runBackground();
        assertEquals("", loading.getValue());
        assertEquals(List.of(Optional.empty()), this.saved);
        assertEquals("result.bmp *", title.getValue());
        assertEquals(target.file().toString(), image.locationText().getValue());
        this.viewModel.undo();
        assertEquals("result.bmp", title.getValue());
        assertEquals(image.outputProperty().get().argb(3, 2), ImageFiles.read(target.file()).argb(3, 2));
        assertEquals(target.file(), this.viewModel.getRecentFiles().getFirst());
    }

    @Test
    void missingMemoryKeepsTheLastResult() {
        final var model = TestModels.create(this.folder, Runnable::run, this.background::add);
        model.open(List.of(this.first), this.failures::addAll);
        runBackground();
        final var image = model.selectedProperty().get();
        model.getChain().add(INVERT);
        // instead of the calculation
        this.background.clear();
        image.show(null);
        assertEquals("Not enough memory for the calculation", model.timeText().getValue());
        assertSame(image.getOriginal(), image.outputProperty().get());

        model.getChain().add(INVERT);
        runBackground();
        assertEquals(image.getChain().chain(), image.calculationProperty().get().chain());
        assertTrue(model.timeText().getValue().endsWith(" ms"), model.timeText().getValue());
    }

    @Test
    void savingDoesNotWaitForTheCalculation() throws IOException {
        final var model = TestModels.create(this.folder, Runnable::run, this.background::add);
        model.open(List.of(this.first), this.failures::addAll);
        runBackground();
        model.getChain().add(INVERT);
        final var image = model.selectedProperty().get();
        final var target = new SaveTarget(this.folder.resolve("result.png"), ImageFormat.PNG, 1);
        model.save(image, target, this.saved::add);
        assertEquals(List.of(Optional.empty()), this.saved);
        assertSame(image.getOriginal(), image.outputProperty().get());
        runBackground();
        assertEquals(image.outputProperty().get(), ImageFiles.read(target.file()));
    }

    @Test
    void theRequestedResultBelongsToTheCurrentChain() {
        final var model = TestModels.create(this.folder, Runnable::run, this.background::add);
        final var results = new ArrayList<Optional<PixelImage>>();
        model.requestResult(results::add);
        assertEquals(List.of(), this.background);

        model.open(List.of(this.first), this.failures::addAll);
        runBackground();
        final var image = model.selectedProperty().get();
        model.getChain().add(INVERT);
        // the calculation has not finished and the original is shown
        model.originalVisibleProperty().set(true);
        model.requestResult(results::add);
        runBackground();
        assertEquals(INVERT, image.calculationProperty().get().chain());
        assertEquals(List.of(Optional.of(image.outputProperty().get())), results);
        model.requestResult(results::add);
        runBackground();
        assertSame(image.outputProperty().get(), results.getLast().orElseThrow());
    }

    @Test
    void anImageIsBeingSavedUntilItChanges() {
        final var image = openImage();
        final var chain = this.viewModel.getChain();
        chain.add(INVERT);
        assertFalse(this.viewModel.isBeingSaved(image));
        this.viewModel.save(image, pngTarget(), this.saved::add);
        assertTrue(this.viewModel.isBeingSaved(image));
        assertEquals(List.of(), this.viewModel.getModifiedImages());
        chain.add(INVERT);
        assertFalse(this.viewModel.isBeingSaved(image));
        assertEquals(List.of(image), this.viewModel.getModifiedImages());
    }

    @Test
    void anImageIsClosedAfterItWasSaved() {
        final var image = openImage();
        final var chain = this.viewModel.getChain();
        chain.add(INVERT);
        this.viewModel.save(image, pngTarget(), this.saved::add);
        // undoing a change leads back to the state that is being saved
        chain.add(INVERT);
        this.viewModel.undo();
        this.viewModel.afterSaving(image, () -> this.closed.add("closed"));
        assertEquals(List.of(), this.closed);
        runBackground();
        assertEquals(List.of("closed"), this.closed);
        assertFalse(this.viewModel.isBeingSaved(image));
    }

    @Test
    void aFailedSaveKeepsTheImageOpen() {
        final var image = openImage();
        this.viewModel.getChain().add(INVERT);
        this.viewModel.save(image, impossibleTarget(), this.saved::add);
        this.viewModel.afterSaving(image, () -> this.closed.add("not after a failure"));
        runBackground();
        assertEquals(List.of(), this.closed);
        assertEquals(List.of(image), this.viewModel.getModifiedImages());
        final var failure = this.saved.getLast().orElseThrow();
        assertTrue(failure.endsWith("a.png: cannot be written (file or folder not found)"), failure);
    }

    @Test
    void aFailedSaveKeepsTheWindowOpen() {
        final var image = openImage();
        this.viewModel.getChain().add(INVERT);
        this.viewModel.save(image, impossibleTarget(), this.saved::add);
        this.viewModel.afterSaving(() -> this.closed.add("closed"));
        runBackground();
        assertTrue(this.saved.getFirst().isPresent());
        assertTrue(image.modifiedProperty().get());
        assertEquals(Optional.empty(), image.getSaveTarget());
        assertEquals(List.of(), this.closed);

        // the next attempt succeeds
        this.viewModel.save(image, pngTarget(), this.saved::add);
        this.viewModel.afterSaving(() -> this.closed.add("closed"));
        assertEquals(List.of(), this.closed);
        runBackground();
        assertEquals(List.of("closed"), this.closed);
        this.viewModel.afterSaving(() -> this.closed.add("again"));
        assertEquals(List.of("closed", "again"), this.closed);
    }

    @Test
    void samplesAndPastedImagesHaveNoFile() {
        this.viewModel.open(SampleImage.COLORS);
        runBackground();
        this.viewModel.paste(this.viewModel.selectedProperty().get().getOriginal());
        this.viewModel.paste(this.viewModel.selectedProperty().get().getOriginal());
        assertEquals(List.of("Colors", "Pasted image 1", "Pasted image 2"), names());
        assertEquals("Pasted image 2 edited.png",
                this.viewModel.selectedProperty().get().getSuggestedFileName());
        assertEquals("Not saved yet", this.viewModel.selectedProperty().get().locationText().getValue());
        assertEquals(List.of(), this.viewModel.getRecentFiles());
    }

    @Test
    void recentFilesAreStored() throws IOException {
        open(this.first, this.second, this.third);
        open(this.first);
        assertEquals(List.of(this.third, this.second, this.first), this.viewModel.getRecentFiles());
        final var next = TestModels.create(this.folder);
        assertEquals(this.viewModel.getRecentFiles(), next.getRecentFiles());
        Files.delete(this.second);
        next.open(List.of(this.second, this.first), this.failures::addAll);
        assertEquals(List.of(this.first, this.third), next.getRecentFiles());
        assertEquals(1, this.failures.size());
    }

    private void runBackground() {
        this.background.forEach(Runnable::run);
        this.background.clear();
    }

    private List<String> names() {
        return this.viewModel.getImages().stream().map(ImageViewModel::getName).toList();
    }

    private String selectedName() {
        return this.viewModel.selectedProperty().get().getName();
    }

    private ImageViewModel openImage() {
        open(this.first);
        return this.viewModel.selectedProperty().get();
    }

    private SaveTarget pngTarget() {
        return new SaveTarget(this.folder.resolve("a.png"), ImageFormat.PNG, 1);
    }

    /// A target in a folder that does not exist.
    private SaveTarget impossibleTarget() {
        return new SaveTarget(this.folder.resolve("missing").resolve("a.png"), ImageFormat.PNG, 1);
    }

    private void open(final Path... files) {
        this.viewModel.open(List.of(files), this.failures::addAll);
        runBackground();
    }
}
