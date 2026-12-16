package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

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

import name.ulbricht.pixelmatrix.image.UnsupportedImageException;

class MainViewModelTest {

    @TempDir
    private Path folder;
    private final List<OpenFailure> failures = new ArrayList<>();
    private final List<Runnable> background = new ArrayList<>();
    private final MainViewModel viewModel = new MainViewModel(this.background::add, Runnable::run, Runnable::run);
    private Path first;
    private Path second;
    private Path third;

    @BeforeEach
    void writeImages() throws IOException {
        this.first = TestImages.write(this.folder, "first.png", 8, 4);
        this.second = TestImages.write(this.folder, "second.png", 4, 4);
        this.third = TestImages.write(this.folder, "third.png", 2, 4);
    }

    @Test
    void imagesAreReadInTheBackground() {
        this.viewModel.open(List.of(this.first, this.second), this.failures::addAll);
        assertEquals(2, this.viewModel.loadingProperty().get());
        assertEquals(List.of(), this.viewModel.getImages());

        runBackground();
        assertEquals(0, this.viewModel.loadingProperty().get());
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
        assertEquals(0, this.viewModel.loadingProperty().get());
    }

    @Test
    void failuresDoNotStopTheOtherFiles() throws IOException {
        final var text = Files.writeString(this.folder.resolve("text.png"), "text");
        open(this.folder.resolve("missing.png"), this.first, text);
        assertEquals(List.of("first.png"), names());
        assertEquals(2, this.failures.size());
        assertInstanceOf(NoSuchFileException.class, this.failures.getFirst().cause());
        assertInstanceOf(UnsupportedImageException.class, this.failures.getLast().cause());
        assertEquals(0, this.viewModel.loadingProperty().get());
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
        open(this.first);
        assertEquals(Optional.of(this.folder), this.viewModel.getLastFolder());
    }

    @Test
    void commandsWithoutImageDoNothing() {
        this.viewModel.zoomIn();
        this.viewModel.zoomOut();
        this.viewModel.fit();
        this.viewModel.showOriginalSize();
        this.viewModel.closeSelected();
        assertNull(this.viewModel.selectedProperty().get());
    }

    private void open(final Path... files) {
        this.viewModel.open(List.of(files), this.failures::addAll);
        runBackground();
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
}
