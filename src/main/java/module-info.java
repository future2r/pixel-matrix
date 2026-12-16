/// Pixel Matrix: a laboratory for image matrices.
///
/// Besides the JDK, it needs JavaFX and an implementation of Jakarta JSON Processing at runtime.
module name.ulbricht.pixelmatrix {
    requires java.desktop; // reads the image files
    requires java.prefs;
    requires jakarta.json;
    requires javafx.controls;
    requires javafx.fxml;

    // Optional: without this module, only the plain Java engine is available
    requires static jdk.incubator.vector;

    // Only the JavaFX launcher needs access, to create the application class
    exports name.ulbricht.pixelmatrix to javafx.graphics;

    opens name.ulbricht.pixelmatrix.view to javafx.fxml;
}
