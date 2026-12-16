package name.ulbricht.pixelmatrix.matrix;

import java.util.Arrays;

import name.ulbricht.pixelmatrix.Messages;

/// An immutable square matrix with 3, 5 or 7 rows.
public final class Matrix {

    private final int size;
    private final double[] values;

    private Matrix(final int size, final double[] values) {
        if (size != 3 && size != 5 && size != 7) {
            throw new IllegalArgumentException(Messages.format("step.error.size", size));
        }
        if (values.length != size * size) {
            throw new IllegalArgumentException("A matrix with " + size + " rows needs " + size * size
                    + " values, not " + values.length);
        }
        for (final var value : values) {
            Numbers.requireFinite(value);
        }
        this.size = size;
        this.values = values;
    }

    /// Creates a matrix from its values, row by row.
    ///
    /// @param values 9, 25 or 49 finite values
    /// @return the matrix
    /// @throws IllegalArgumentException if the number of values does not fit or a value is not finite
    public static Matrix of(final double... values) {
        return new Matrix((int) Math.round(Math.sqrt(values.length)), values.clone());
    }

    /// {@return the matrix that changes nothing: 1 in the center and 0 everywhere else}
    ///
    /// @param size the number of rows: 3, 5 or 7
    public static Matrix center(final int size) {
        final var values = new double[size * size];
        values[values.length / 2] = 1;
        return new Matrix(size, values);
    }

    /// {@return the number of rows, which is also the number of columns}
    public int size() {
        return this.size;
    }

    /// {@return the number of rows on each side of the center}
    public int radius() {
        return this.size / 2;
    }

    /// {@return the value at a position}
    ///
    /// @param row    the row, from 0 at the top
    /// @param column the column, from 0 at the left
    public double value(final int row, final int column) {
        return this.values[index(row, column)];
    }

    /// {@return a copy of this matrix with one value changed}
    ///
    /// @param row    the row, from 0 at the top
    /// @param column the column, from 0 at the left
    /// @param value  the new value, finite
    public Matrix with(final int row, final int column, final double value) {
        final var changed = this.values.clone();
        changed[index(row, column)] = value;
        return new Matrix(this.size, changed);
    }

    /// {@return a matrix of another size with the same center}
    ///
    /// Growing adds zeros around the values, shrinking cuts off the outer values.
    ///
    /// @param newSize the number of rows: 3, 5 or 7
    public Matrix resized(final int newSize) {
        final var resized = new double[newSize * newSize];
        final var shift = (newSize - this.size) / 2;
        for (var row = Math.max(0, -shift); row < Math.min(this.size, newSize - shift); row++) {
            for (var column = Math.max(0, -shift); column < Math.min(this.size, newSize - shift); column++) {
                resized[(row + shift) * newSize + column + shift] = this.values[row * this.size + column];
            }
        }
        return new Matrix(newSize, resized);
    }

    /// {@return the sum of all values}
    public double sum() {
        return Arrays.stream(this.values).sum();
    }

    /// {@return the values row by row, as a new array}
    public double[] toArray() {
        return this.values.clone();
    }

    private int index(final int row, final int column) {
        if (row < 0 || row >= this.size || column < 0 || column >= this.size) {
            throw new IndexOutOfBoundsException("No value at row " + row + ", column " + column);
        }
        return row * this.size + column;
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof final Matrix matrix && Arrays.equals(this.values, matrix.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(this.values);
    }

    @Override
    public String toString() {
        return "Matrix" + Arrays.toString(this.values);
    }
}
