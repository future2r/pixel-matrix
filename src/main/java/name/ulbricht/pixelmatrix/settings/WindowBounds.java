package name.ulbricht.pixelmatrix.settings;

/// The place of the main window on the screen.
///
/// @param x         the left edge of the window while it is not maximized
/// @param y         the upper edge of the window while it is not maximized
/// @param width     the width of the window while it is not maximized
/// @param height    the height of the window while it is not maximized
/// @param maximized whether the window is maximized
public record WindowBounds(double x, double y, double width, double height, boolean maximized) {
}
