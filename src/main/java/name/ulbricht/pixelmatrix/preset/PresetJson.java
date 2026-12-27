package name.ulbricht.pixelmatrix.preset;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonNumber;
import jakarta.json.JsonObject;
import jakarta.json.JsonString;
import jakarta.json.JsonValue;
import jakarta.json.stream.JsonGenerator;

import name.ulbricht.pixelmatrix.Messages;
import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Divisor;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.NumberText;
import name.ulbricht.pixelmatrix.matrix.Step;

/// Converts presets from and to JSON. This is the only class that uses a JSON library.
final class PresetJson {

    private static final int FORMAT = 1;
    private static final String AUTOMATIC = "auto";
    /// Numbers are JSON numbers, or texts if they are fractions.
    private static final NumberText NUMBERS = new NumberText(Locale.ROOT);

    /// The content of a file.
    record Content(String name, Chain chain) {
    }

    private PresetJson() {
    }

    /// {@return the content of a preset}
    ///
    /// @throws IOException if the text is not a valid preset; the message names the reason
    static Content parse(final String text) throws IOException {
        try (var parser = Json.createParser(new StringReader(text))) {
            parser.next();
            final var root = parser.getObject();
            // reports text after the object
            parser.hasNext();
            final var format = number(root.get("format"), "format");
            if (format != FORMAT) {
                throw error("version", NUMBERS.format(format));
            }
            final var steps = new ArrayList<Step>();
            for (final var step : array(root, "steps")) {
                steps.add(step(object(step)));
            }
            final var name = text(root.get("name"), "name").strip();
            if (name.isEmpty()) {
                throw error("noName");
            }
            if (steps.isEmpty()) {
                throw error("noSteps");
            }
            return new Content(name, new Chain(steps));
        } catch (final IllegalArgumentException e) {
            // thrown by the steps for numbers they cannot use
            throw new IOException(Messages.format("preset.error.values", e.getMessage()), e);
        } catch (final RuntimeException e) {
            // not only a JsonException: the library has limits for the depth and the length of numbers
            throw new IOException(Messages.format("preset.error.syntax", Messages.describe(e)), e);
        }
    }

    private static Step step(final JsonObject json) throws IOException {
        final var type = text(json.get("type"), "type");
        final var strength = number(json, "strength", 1.0);
        final var enabled = isEnabled(json);
        return switch (type) {
            case "convolution" -> new Convolution(matrix(json, "matrix"), divisor(json), number(json, "offset", 0.0),
                    edge(json), strength, enabled);
            case "gradient" -> new Gradient(matrix(json, "horizontal"), matrix(json, "vertical"),
                    number(json, "divisor", 1.0), edge(json), strength, enabled);
            case "color" -> {
                final var offsets = offsets(json);
                yield new ColorTransform(matrix(json, "matrix"), offsets.get(0), offsets.get(1), offsets.get(2),
                        strength, enabled);
            }
            default -> throw error("type", type);
        };
    }

    private static List<Double> offsets(final JsonObject json) throws IOException {
        if (!json.containsKey("offset")) {
            return List.of(0.0, 0.0, 0.0);
        }
        final var offsets = numbers(array(json, "offset"), "offset");
        if (offsets.size() != 3) {
            throw error("offsets");
        }
        return offsets;
    }

    private static boolean isEnabled(final JsonObject json) throws IOException {
        final var value = json.getOrDefault("enabled", JsonValue.TRUE);
        if (!value.equals(JsonValue.TRUE) && !value.equals(JsonValue.FALSE)) {
            throw error("boolean", "enabled");
        }
        return value.equals(JsonValue.TRUE);
    }

    private static Divisor divisor(final JsonObject json) throws IOException {
        final var value = json.get("divisor");
        final var automatic = value == null
                || value instanceof final JsonString text && text.getString().equals(AUTOMATIC);
        return automatic ? Divisor.AUTOMATIC : Divisor.of(number(value, "divisor"));
    }

    private static EdgeMode edge(final JsonObject json) throws IOException {
        final var name = json.containsKey("edge") ? text(json.get("edge"), "edge") : name(EdgeMode.REPEAT);
        for (final var edge : EdgeMode.values()) {
            if (name(edge).equals(name)) {
                return edge;
            }
        }
        throw error("edge", name);
    }

    private static String name(final EdgeMode edge) {
        return edge.name().toLowerCase(Locale.ROOT);
    }

    private static Matrix matrix(final JsonObject json, final String key) throws IOException {
        final var rows = array(json, key);
        final var values = new ArrayList<Double>();
        for (final var row : rows) {
            final var numbers = row instanceof final JsonArray array ? numbers(array, key) : List.<Double>of();
            if (numbers.size() != rows.size()) {
                throw error("matrix", key);
            }
            values.addAll(numbers);
        }
        return Matrix.of(values.stream().mapToDouble(Double::doubleValue).toArray());
    }

    private static List<Double> numbers(final JsonArray array, final String key) throws IOException {
        final var numbers = new ArrayList<Double>();
        for (final var value : array) {
            numbers.add(number(value, key));
        }
        return numbers;
    }

    private static double number(final JsonObject json, final String key, final double defaultValue)
            throws IOException {
        return json.containsKey(key) ? number(json.get(key), key) : defaultValue;
    }

    /// {@return a number}
    ///
    /// @throws IOException if the value is no number or missing, which is `null`
    private static double number(final JsonValue value, final String key) throws IOException {
        final var number = switch (value) {
            case final JsonNumber json -> OptionalDouble.of(json.doubleValue());
            case final JsonString json -> NUMBERS.parse(json.getString());
            case null, default -> OptionalDouble.empty();
        };
        return number.orElseThrow(() -> error("number", key));
    }

    /// {@return a text}
    ///
    /// @throws IOException if the value is no text or missing, which is `null`
    private static String text(final JsonValue value, final String key) throws IOException {
        if (value instanceof final JsonString text) {
            return text.getString();
        }
        throw error("text", key);
    }

    private static JsonArray array(final JsonObject json, final String key) throws IOException {
        if (json.get(key) instanceof final JsonArray array) {
            return array;
        }
        throw error("list", key);
    }

    private static JsonObject object(final JsonValue value) throws IOException {
        if (value instanceof final JsonObject object) {
            return object;
        }
        throw error("step");
    }

    /// {@return a preset as JSON}
    static String format(final String name, final Chain chain) {
        final var text = new StringWriter();
        final var factory = Json.createGeneratorFactory(Map.of(JsonGenerator.PRETTY_PRINTING, true));
        try (var json = factory.createGenerator(text)) {
            json.writeStartObject().write("format", FORMAT).write("name", name).writeStartArray("steps");
            chain.steps().forEach(step -> write(json, step));
            json.writeEnd().writeEnd();
        }
        return text.toString().strip() + "\n";
    }

    private static void write(final JsonGenerator json, final Step step) {
        json.writeStartObject();
        switch (step) {
            case final Convolution convolution -> {
                json.write("type", "convolution");
                write(json, "matrix", convolution.matrix());
                json.writeKey("divisor");
                convolution.divisor().fixed().ifPresentOrElse(value -> write(json, value),
                        () -> json.write(AUTOMATIC));
                write(json, "offset", convolution.offset());
                json.write("edge", name(convolution.edge()));
            }
            case final Gradient gradient -> {
                json.write("type", "gradient");
                write(json, "horizontal", gradient.horizontal());
                write(json, "vertical", gradient.vertical());
                write(json, "divisor", gradient.divisor());
                json.write("edge", name(gradient.edge()));
            }
            case final ColorTransform color -> {
                json.write("type", "color");
                write(json, "matrix", color.matrix());
                json.writeStartArray("offset");
                write(json, color.redOffset());
                write(json, color.greenOffset());
                write(json, color.blueOffset());
                json.writeEnd();
            }
        }
        write(json, "strength", step.strength());
        json.write("enabled", step.enabled()).writeEnd();
    }

    private static void write(final JsonGenerator json, final String key, final Matrix matrix) {
        json.writeStartArray(key);
        for (var row = 0; row < matrix.size(); row++) {
            json.writeStartArray();
            for (var column = 0; column < matrix.size(); column++) {
                write(json, matrix.value(row, column));
            }
            json.writeEnd();
        }
        json.writeEnd();
    }

    private static void write(final JsonGenerator json, final String key, final double value) {
        json.writeKey(key);
        write(json, value);
    }

    private static void write(final JsonGenerator json, final double value) {
        final var text = NUMBERS.format(value);
        if (text.contains("/")) {
            json.write(text);
        } else {
            json.write(new BigDecimal(text));
        }
    }

    private static IOException error(final String key, final Object... values) {
        return new IOException(Messages.format("preset.error." + key, values));
    }
}
