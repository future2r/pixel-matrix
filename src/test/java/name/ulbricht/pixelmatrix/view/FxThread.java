package name.ulbricht.pixelmatrix.view;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

/// Runs parts of the tests on the JavaFX thread and waits for them. JavaFX starts with the first of them, on its
/// headless platform (`test.jvm.options` in the POM), so the tests need no display and open no window.
final class FxThread {

    private static boolean started;

    private FxThread() {
    }

    /// A part of a test.
    @FunctionalInterface
    interface Action {

        void run() throws Exception;
    }

    static void run(final Action action) throws Exception {
        call(() -> {
            action.run();
            return null;
        });
    }

    static <T> T call(final Callable<T> action) throws Exception {
        startToolkit();
        final var result = new CompletableFuture<T>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (final Throwable e) {
                result.completeExceptionally(e);
            }
        });
        return result.get(60, TimeUnit.SECONDS);
    }

    private static synchronized void startToolkit() throws InterruptedException {
        if (!started) {
            final var ready = new CountDownLatch(1);
            Platform.setImplicitExit(false);
            Platform.startup(ready::countDown);
            if (!ready.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("JavaFX does not start");
            }
            started = true;
        }
    }
}
