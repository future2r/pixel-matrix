package name.ulbricht.pixelmatrix.view;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import javafx.application.Platform;

/// Where the view models run their work. Tests replace the threads.
///
/// @param files         reads and writes images, one after the other
/// @param calculation   applies the chains, one after the other
/// @param library       reads and writes presets and calculates their thumbnails
/// @param userInterface runs changes of the state on the JavaFX thread
record Threads(Executor files, Executor calculation, Executor library, Executor userInterface) {

    /// {@return the threads of the application}
    static Threads create() {
        return new Threads(singleThread("image-files"), singleThread("calculator"), singleThread("library"),
                Platform::runLater);
    }

    private static Executor singleThread(final String name) {
        return Executors.newSingleThreadExecutor(Thread.ofPlatform().name(name).daemon().factory());
    }
}
