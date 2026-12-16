package name.ulbricht.pixelmatrix.view;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import name.ulbricht.pixelmatrix.engine.Calculation;
import name.ulbricht.pixelmatrix.engine.EngineType;
import name.ulbricht.pixelmatrix.engine.PixelImage;

/// Applies chains in the background with the engine selected by the user.
final class Calculator {

    private final Executor background;
    private final Executor userInterface;
    private final ObjectProperty<EngineType> engineType =
            new SimpleObjectProperty<>(this, "engineType", EngineType.preferred());

    /// Creates a calculator.
    ///
    /// @param background    calculates, one chain after the other; each one uses all processors
    /// @param userInterface delivers the results on the JavaFX thread
    Calculator(final Executor background, final Executor userInterface) {
        this.background = background;
        this.userInterface = userInterface;
    }

    ObjectProperty<EngineType> engineTypeProperty() {
        return this.engineType;
    }

    /// Calculates in the background.
    ///
    /// @param source   the image
    /// @param state    the chain and the selected step
    /// @param previous the previous calculation for the image, or `null`
    /// @param onResult receives the result, or `null` if there is not enough memory
    void calculate(final PixelImage source, final ChainState state, final Calculation previous,
            final Consumer<Calculation> onResult) {
        final var type = this.engineType.get();
        this.background.execute(() -> {
            final var result = run(source, state, type, previous);
            this.userInterface.execute(() -> onResult.accept(result));
        });
    }

    private static Calculation run(final PixelImage source, final ChainState state, final EngineType type,
            final Calculation previous) {
        try {
            return Calculation.run(source, state.chain(), state.selected(), type, previous);
        } catch (OutOfMemoryError _) {
            return null;
        }
    }
}
