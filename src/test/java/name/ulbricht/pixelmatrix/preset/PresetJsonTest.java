package name.ulbricht.pixelmatrix.preset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Divisor;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;

class PresetJsonTest {

    static List<Preset> builtIn() {
        return BuiltInPresets.all();
    }

    @ParameterizedTest
    @MethodSource("builtIn")
    void builtInPresetsSurvive(final Preset preset) throws IOException {
        final var content = PresetJson.parse(PresetJson.format(preset.name(), preset.chain()));
        assertEquals(preset.name(), content.name());
        assertEquals(preset.chain(), content.chain());
    }

    @Test
    void allParametersSurvive() throws IOException {
        final var matrix = Matrix.of(1.0 / 9, -0.125, 1e-7, 4, 5, 6, 7, 8, 1234567.5);
        final var chain = new Chain(
                new Convolution(matrix, Divisor.of(-2.5), 12.75, EdgeMode.WRAP, 0.35, false),
                new Gradient(matrix, Matrix.center(3), 1.0 / 3, EdgeMode.BLACK, 0, false),
                new ColorTransform(matrix, -1, 2.0 / 3, 255, 0.5, false));
        final var text = PresetJson.format("Größe \"7\"", chain);
        assertTrue(text.contains("\"1/9\""), text);
        assertEquals(new PresetJson.Content("Größe \"7\"", chain), PresetJson.parse(text));
    }

    @Test
    void missingValuesHaveDefaults() throws IOException {
        final var content = PresetJson.parse("""
                {"format": 1, "name": " Blur ", "steps": [
                  {"type": "convolution", "matrix": [[1, 2, 1], [2, "4", 2], [1, 2, 1]]},
                  {"type": "color", "matrix": [[1, 0, 0], [0, 1, 0], [0, 0, 1]]}
                ]}""");
        assertEquals("Blur", content.name());
        assertEquals(new Chain(new Convolution(Matrix.of(1, 2, 1, 2, 4, 2, 1, 2, 1)),
                new ColorTransform(Matrix.center(3).with(0, 0, 1).with(2, 2, 1), 0, 0, 0)), content.chain());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '~', textBlock = """
            nothing                                       | no valid JSON
            []                                            | no valid JSON
            {}                                            | "format" is not a number
            {"format":2}                                  | unknown format version 2
            {"format":1}                                  | "steps" is not a list
            {"format":1,"name":"a","steps":[]}            | there are no steps
            {"format":1,"name":" ","steps":[]}            | the name is empty
            {"format":1,"steps":[]}                       | "name" is not a text
            {"format":1,"steps":[1]}                      | a step is not an object
            {"format":1,"steps":[{}]}                     | "type" is not a text
            {"format":1,"steps":[{"type":"x"}]}           | unknown type of step "x"
            {"format":1,"steps":[{"type":"color"}]}       | "matrix" is not a list
            {"format":1,"steps":[{"type":"color","matrix":[[1,2]]}]}              | "matrix" is not a square matrix
            {"format":1,"steps":[{"type":"color","matrix":[1]}]}                  | "matrix" is not a square matrix
            {"format":1,"steps":[{"type":"color","offset":[1]}]}                  | "offset" of a color step
            {"format":1,"steps":[{"type":"convolution","matrix":[[1]]}]}          | numbers that do not work
            {"format":1,"steps":[{"type":"convolution","strength":"x"}]}          | "strength" is not a number
            {"format":1,"steps":[{"type":"convolution","matrix":[[true]]}]}       | "matrix" is not a number
            """)
    void invalidFilesNameTheReason(final String text, final String reason) {
        final var message = assertThrows(IOException.class, () -> PresetJson.parse(text)).getMessage();
        assertTrue(message.startsWith(reason), message);
    }

    @Test
    void numbersTheStepsRejectAreReported() {
        final var identity = "[[1,0,0],[0,1,0],[0,0,1]]";
        for (final var values : List.of("\"divisor\":0", "\"strength\":2", "\"edge\":\"x\"", "\"offset\":1e999")) {
            assertThrows(IOException.class, () -> PresetJson.parse(
                    "{\"format\":1,\"name\":\"a\",\"steps\":[{\"type\":\"convolution\",\"matrix\":" + identity + ","
                            + values + "}]}"), values);
        }
    }
}
