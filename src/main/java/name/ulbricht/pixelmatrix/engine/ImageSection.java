package name.ulbricht.pixelmatrix.engine;

/// A part of an image as it appears on the screen.
///
/// @param left   the position in the image at the left edge of the section, in image pixels
/// @param top    the position in the image at the upper edge of the section, in image pixels
/// @param zoom   the number of screen pixels per image pixel, greater than 0
/// @param width  the width of the section in screen pixels
/// @param height the height of the section in screen pixels
public record ImageSection(double left, double top, double zoom, int width, int height) {
}
