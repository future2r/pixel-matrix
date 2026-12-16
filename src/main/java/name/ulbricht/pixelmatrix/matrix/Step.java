package name.ulbricht.pixelmatrix.matrix;

/// One change of an image: a matrix with its parameters.
public sealed interface Step permits Convolution, Gradient, ColorTransform {

    /// {@return the share of the result, from 0 (input unchanged) to 1 (result only)}
    double strength();

    /// {@return whether the step takes part in the calculation}
    boolean enabled();
}
