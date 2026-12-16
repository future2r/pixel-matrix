package name.ulbricht.pixelmatrix.view;

import java.util.function.Function;

import javafx.util.StringConverter;

/// Gives the values of a selection list that cannot be edited their texts.
final class ValueConverter<T> extends StringConverter<T> {

    private final Function<T, String> toText;

    ValueConverter(final Function<T, String> toText) {
        this.toText = toText;
    }

    @Override
    public String toString(final T value) {
        return value == null ? "" : this.toText.apply(value);
    }

    @Override
    public T fromString(final String text) {
        throw new UnsupportedOperationException("The list cannot be edited");
    }
}
