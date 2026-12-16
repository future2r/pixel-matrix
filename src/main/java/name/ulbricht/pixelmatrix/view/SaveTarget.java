package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;

import name.ulbricht.pixelmatrix.image.ImageFormat;

/// Where and how a result is saved.
///
/// @param file    the file
/// @param format  its format
/// @param quality the quality from 0 to 1; only for JPEG
public record SaveTarget(Path file, ImageFormat format, double quality) {

    /// The quality if the user selects none.
    public static final double DEFAULT_QUALITY = 0.9;
}
