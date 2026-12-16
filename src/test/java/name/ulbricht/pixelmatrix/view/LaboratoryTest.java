package name.ulbricht.pixelmatrix.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Step;
import name.ulbricht.pixelmatrix.settings.InMemoryPreferencesFactory;
import name.ulbricht.pixelmatrix.view.StepViewModel.Kind;

/// The chain, the editor and the lens together, without their views.
class LaboratoryTest {

    private final Locale defaultLocale = Locale.getDefault(Locale.Category.FORMAT);
    private final List<Runnable> calculations = new ArrayList<>();
    @TempDir
    private Path folder;
    private MainViewModel viewModel;
    private ChainViewModel chain;
    private StepViewModel step;
    private LensViewModel lens;
    private ImageViewModel image;

    @BeforeEach
    void openImages() throws IOException {
        Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);
        InMemoryPreferencesFactory.reset();
        this.viewModel = TestModels.create(this.folder, Runnable::run, this.calculations::add);
        this.chain = this.viewModel.getChain();
        this.step = this.viewModel.getStep();
        this.lens = this.viewModel.getLens();
        this.viewModel.open(List.of(TestImages.write(this.folder, "other.png", 4, 4),
                TestImages.write(this.folder, "image.png", 20, 10)), failures -> {
                    throw new AssertionError(failures);
                });
        this.image = this.viewModel.selectedProperty().get();
        this.image.resizeView(20, 10);
        calculate();
    }

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(Locale.Category.FORMAT, this.defaultLocale);
    }

    @Test
    void stepsAreAddedMovedDuplicatedAndRemoved() {
        this.chain.addConvolution();
        this.chain.addColor();
        assertEquals(List.of("Convolution 3×3", "Color"), names());
        assertEquals(1, this.chain.selectedProperty().get());
        assertFalse(this.chain.canMoveDown().get());

        this.chain.moveUp();
        assertEquals(List.of("Color", "Convolution 3×3"), names());
        assertEquals(0, this.chain.selectedProperty().get());
        this.chain.addGradient();
        assertEquals(List.of("Color", "Gradient 3×3", "Convolution 3×3"), names());
        this.chain.duplicate();
        assertEquals(List.of("Color", "Gradient 3×3", "Gradient 3×3", "Convolution 3×3"), names());
        this.chain.remove();
        this.chain.remove();
        this.chain.remove();
        assertEquals(List.of("Color"), names());
        this.chain.remove();
        assertEquals(-1, this.chain.selectedProperty().get());
        assertEquals(Kind.NONE, this.step.kindProperty().get());
    }

    @Test
    void eachImageHasItsOwnChain() {
        this.chain.addConvolution();
        this.viewModel.selectedProperty().set(this.viewModel.getImages().getFirst());
        assertEquals(List.of(), names());
        this.chain.addColor();
        this.viewModel.selectedProperty().set(this.image);
        assertEquals(List.of("Convolution 3×3"), names());
        assertEquals(Kind.CONVOLUTION, this.step.kindProperty().get());
        this.viewModel.undo();
        assertEquals(List.of(), names());
    }

    @Test
    void numbersTakeEffectAtOnce() {
        this.chain.addConvolution();
        enter(0, "0,5");
        assertEquals(0.5, convolution().matrix().value(0, 0));
        assertEquals("1,5", this.step.getDivisor().textProperty().get());
        enter(1, "1/9");
        assertEquals(1 / 9.0, convolution().matrix().value(0, 1));
        assertEquals("1/9", text(1));
        // text and number differ, but the text stays as entered
        enter(2, "2,50");
        assertEquals("2,50", text(2));
    }

    @Test
    void invalidNumbersAreMarkedAndHaveNoEffect() {
        this.chain.addConvolution();
        enter(4, "2");
        enter(4, "2.5");
        assertFalse(input(4).validProperty().get());
        assertEquals(2, convolution().matrix().value(1, 1));
        // another change does not touch the invalid text
        this.step.strengthProperty().set(0.5);
        assertEquals("2.5", text(4));
        // another step does
        this.chain.addConvolution();
        assertTrue(input(4).validProperty().get());
        assertEquals("1", text(4));

        this.step.automaticDivisorProperty().set(false);
        this.step.getDivisor().textProperty().set("0");
        assertFalse(this.step.getDivisor().validProperty().get());
        assertEquals(1, convolution().divisor().fixed().orElseThrow());
        this.step.getDivisor().textProperty().set("3");
        assertTrue(this.step.getDivisor().validProperty().get());
        assertEquals(3, convolution().divisor().fixed().orElseThrow());
    }

    @Test
    void theAutomaticDivisorReplacesInvalidInput() {
        this.chain.addConvolution();
        this.step.automaticDivisorProperty().set(false);
        this.step.getDivisor().textProperty().set("x");
        assertFalse(this.step.getDivisor().validProperty().get());
        this.step.automaticDivisorProperty().set(true);
        assertEquals("1", this.step.getDivisor().textProperty().get());
        assertTrue(this.step.getDivisor().validProperty().get());
    }

    @Test
    void anImpossibleAutomaticDivisorIsNotSelected() {
        this.chain.addConvolution();
        this.step.automaticDivisorProperty().set(false);
        enter(0, "3" + "0".repeat(38));
        enter(1, "3" + "0".repeat(38));
        this.step.automaticDivisorProperty().set(true);
        assertTrue(convolution().divisor().fixed().isPresent());
        assertFalse(this.step.automaticDivisorProperty().get());
    }

    @Test
    void allValuesOfAConvolution() {
        this.chain.addConvolution();
        this.step.sizeProperty().set(5);
        assertEquals(25, this.step.fieldsProperty().get().inputs().size());
        assertEquals("1", text(12));
        this.step.edgeProperty().set(EdgeMode.MIRROR);
        this.step.getOffset().textProperty().set("-12");
        this.step.strengthProperty().set(0.25);
        this.chain.setEnabled(0, false);
        assertEquals(5, convolution().matrix().size());
        assertEquals(EdgeMode.MIRROR, convolution().edge());
        assertEquals(-12, convolution().offset());
        assertEquals(0.25, convolution().strength());
        assertFalse(convolution().enabled());
    }

    @Test
    void bothMatricesOfAGradient() {
        this.chain.addGradient();
        enter(0, "-3");
        this.step.verticalShownProperty().set(true);
        assertEquals("-2", text(1));
        enter(1, "-10");
        final var gradient = (Gradient) selectedStep();
        assertEquals(-3, gradient.horizontal().value(0, 0));
        assertEquals(-10, gradient.vertical().value(0, 1));
        this.step.getDivisor().textProperty().set("4");
        assertEquals(4, ((Gradient) selectedStep()).divisor());
        this.step.sizeProperty().set(7);
        assertEquals(7, ((Gradient) selectedStep()).horizontal().size());
    }

    @Test
    void bothMatricesOfAGradientAreUndoneSeparately() {
        this.chain.addGradient();
        enter(0, "-3");
        this.step.verticalShownProperty().set(true);
        enter(0, "-4");
        this.viewModel.undo();
        final var gradient = (Gradient) selectedStep();
        assertEquals(-3, gradient.horizontal().value(0, 0));
        assertEquals(-1, gradient.vertical().value(0, 0));
    }

    @Test
    void theOffsetsOfAColorStepAreInTheLastColumn() {
        this.chain.addColor();
        enter(4, "0,25");
        enter(7, "40");
        final var color = (ColorTransform) selectedStep();
        assertEquals(0.25, color.matrix().value(1, 0));
        assertEquals(40, color.greenOffset());
    }

    @Test
    void addingKeepsDecimalNumbersExact() {
        this.chain.addConvolution();
        input(0).add(0.1);
        input(0).add(0.1);
        input(0).add(0.1);
        assertEquals("0,3", text(0));
        assertEquals(0.3, convolution().matrix().value(0, 0));
    }

    @Test
    void addingPassesNumbersThatCannotBeUsed() {
        this.chain.addConvolution();
        this.step.automaticDivisorProperty().set(false);
        final var divisor = this.step.getDivisor();
        divisor.add(-1);
        assertEquals("0", divisor.textProperty().get());
        assertFalse(divisor.validProperty().get());
        divisor.add(-1);
        assertEquals("-1", divisor.textProperty().get());
        assertEquals(-1, convolution().divisor().fixed().orElseThrow());
        divisor.add(1);
        divisor.add(1);
        assertEquals("1", divisor.textProperty().get());
        divisor.textProperty().set("x");
        divisor.add(1);
        assertEquals("2", divisor.textProperty().get());
    }

    @Test
    void undoShowsTheOldNumbers() {
        this.chain.addConvolution();
        enter(0, "5");
        enter(0, "56");
        enter(1, "7");
        this.viewModel.undo();
        assertEquals("56", text(0));
        assertEquals("0", text(1));
        this.viewModel.undo();
        assertEquals("0", text(0));
        this.viewModel.redo();
        assertEquals("56", text(0));
    }

    @Test
    void onlyTheNewestStateIsCalculatedNext() {
        this.chain.addConvolution();
        enter(4, "2");
        enter(4, "3");
        enter(4, "4");
        assertEquals(1, this.calculations.size());
        final var first = this.calculations.removeFirst();
        first.run();
        assertEquals(1, this.calculations.size());
        calculate();
        assertEquals(this.image.getChain().chain(), this.image.calculationProperty().get().chain());
    }

    @Test
    void theOriginalCanBeShown() {
        invert();
        final var original = this.image.getOriginal();
        this.image.movePointer(0, 0);
        assertNotEquals(original, this.viewModel.picture().getValue());
        final var color = this.viewModel.colorText().getValue();
        this.viewModel.originalVisibleProperty().set(true);
        assertSame(original, this.viewModel.picture().getValue());
        assertNotEquals(color, this.viewModel.colorText().getValue());
    }

    @Test
    void theTimeBelongsToTheSelectedImage() {
        assertEquals("", this.viewModel.timeText().getValue());
        invert();
        assertTrue(this.viewModel.timeText().getValue().matches("\\d+ ms"));
        this.viewModel.selectedProperty().set(this.viewModel.getImages().getFirst());
        assertEquals("", this.viewModel.timeText().getValue());
    }

    @Test
    void anotherEngineCalculatesAgain() {
        invert();
        assertEquals(EngineType.VECTOR, this.image.calculationProperty().get().type());
        this.viewModel.engineTypeProperty().set(EngineType.JAVA);
        calculate();
        assertEquals(EngineType.JAVA, this.image.calculationProperty().get().type());
    }

    @Test
    void theLensExplainsAConvolution() {
        assertEquals("Add a step to see how it calculates a pixel", this.lens.contentProperty().get().title());
        this.chain.addConvolution();
        enter(4, "0,5");
        this.step.automaticDivisorProperty().set(false);
        this.step.getDivisor().textProperty().set("2");
        this.step.getOffset().textProperty().set("-3");
        calculate();
        assertEquals("Point at the image; a click pins the pixel", this.lens.contentProperty().get().title());

        this.image.movePointer(10.5, 5.5);
        final var content = this.lens.contentProperty().get();
        assertEquals("x 10, y 5", content.title());
        assertEquals(3, content.columns());
        // red is 255 * 10 / 20
        assertEquals(new LensViewModel.Cell(this.image.getOriginal().argb(10, 5), "127", "0,5"),
                content.cells().get(4));
        assertEquals(List.of("Sum 63,5 / 2 - 3 = 28,75", "→ 29"), content.lines());

        this.step.strengthProperty().set(0.5);
        calculate();
        assertEquals("→ 50% mixed with 127 → 78",
                this.lens.contentProperty().get().lines().getLast().replace(" ", "").replace("50 %", "50%"));
    }

    @Test
    void theLensShowsTheSelectedChannel() {
        this.chain.addConvolution();
        calculate();
        this.image.movePointer(4.5, 2.5);
        for (final var channel : LensViewModel.Channel.values()) {
            this.lens.channelProperty().set(channel);
            final var value = this.image.getOriginal().argb(4, 2) >> 16 - 8 * channel.ordinal() & 0xFF;
            assertEquals(Integer.toString(value), this.lens.contentProperty().get().cells().get(4).value());
        }
    }

    @Test
    void theLensExplainsTheOtherSteps() {
        this.chain.addGradient();
        calculate();
        this.image.movePointer(10.5, 5.5);
        assertEquals("-1 | -1", this.lens.contentProperty().get().cells().getFirst().weight());
        assertEquals(3, this.lens.contentProperty().get().lines().size());
        this.chain.remove();
        invert();
        assertEquals("R: -1 × 127 + 0 × 127 + 0 × 127 + 255 = 128",
                this.lens.contentProperty().get().lines().getFirst());
        this.chain.setEnabled(0, false);
        calculate();
        assertEquals("This step is switched off", this.lens.contentProperty().get().lines().getLast());
    }

    @Test
    void aPinnedLensStays() {
        invert();
        this.image.movePointer(3, 3);
        this.image.togglePin();
        this.image.movePointer(8, 8);
        assertEquals(new Pixel(3, 3), this.image.lensPixelProperty().get());
        assertEquals(new Pixel(8, 8), this.image.pointerProperty().get());
        this.image.togglePin();
        assertEquals(new Pixel(8, 8), this.image.lensPixelProperty().get());
        this.image.togglePin();
        assertNull(this.image.pinnedProperty().get());
        this.image.togglePin();
        this.image.movePointer(1, 1);
        this.viewModel.releasePin();
        assertEquals(new Pixel(1, 1), this.image.lensPixelProperty().get());
    }

    private void invert() {
        this.chain.addColor();
        enter(0, "-1");
        enter(3, "255");
        calculate();
    }

    private void calculate() {
        while (!this.calculations.isEmpty()) {
            this.calculations.removeFirst().run();
        }
    }

    private NumberInput input(final int index) {
        return this.step.fieldsProperty().get().inputs().get(index);
    }

    private void enter(final int index, final String text) {
        input(index).textProperty().set(text);
    }

    private String text(final int index) {
        return input(index).textProperty().get();
    }

    private Step selectedStep() {
        return this.image.getChain().selectedStep().orElseThrow();
    }

    private Convolution convolution() {
        return (Convolution) selectedStep();
    }

    private List<String> names() {
        return this.chain.getRows().stream().map(row -> row.text().getValue()).toList();
    }

    @Test
    void invalidInputDoesNotMoveToAnotherStep() {
        this.chain.addConvolution();
        this.chain.addConvolution();
        this.chain.select(0);
        final var field = this.step.fieldsProperty().get().inputs().getFirst();
        field.textProperty().set("x");
        assertFalse(field.validProperty().get());
        this.step.fieldsProperty().get().inputs().get(1).textProperty().set("2");
        assertEquals("x", field.textProperty().get());

        this.chain.remove();
        assertEquals("0", this.step.fieldsProperty().get().inputs().getFirst().textProperty().get());
        assertTrue(this.step.fieldsProperty().get().inputs().getFirst().validProperty().get());
    }

    @Test
    void theLensShowsSumsThatAreTooLarge() {
        this.chain.addGradient();
        this.image.movePointer(5, 5);
        this.step.fieldsProperty().get().inputs().get(4).textProperty().set("1" + "0".repeat(30));
        calculate();
        assertTrue(this.lens.contentProperty().get().lines().get(1).endsWith("= ∞"),
                this.lens.contentProperty().get().lines()::toString);
    }

    @Test
    void thePointerFollowsTheZoom() {
        this.image.movePointer(15, 5);
        assertEquals(new Pixel(15, 5), this.image.pointerProperty().get());
        this.image.zoomTo(5);
        assertEquals(new Pixel(11, 5), this.image.pointerProperty().get());
        this.image.togglePin();
        assertEquals(new Pixel(11, 5), this.image.pinnedProperty().get());
        this.image.removePointer();
        this.image.zoomTo(1);
        assertNull(this.image.pointerProperty().get());
    }
}
