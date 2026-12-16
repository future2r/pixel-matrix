package name.ulbricht.pixelmatrix.view;

import java.util.Optional;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.Step;

/// The chain of an image and the step that is being edited.
///
/// @param chain    the chain
/// @param selected the position of the selected step; limited to the chain, -1 if it is empty
public record ChainState(Chain chain, int selected) {

    /// No steps.
    public static final ChainState EMPTY = new ChainState(Chain.EMPTY, -1);

    /// Limits the selection.
    public ChainState {
        selected = chain.steps().isEmpty() ? -1 : Math.clamp(selected, 0, chain.steps().size() - 1);
    }

    /// {@return the selected step, or empty if there are no steps}
    public Optional<Step> selectedStep() {
        return this.chain.steps().isEmpty() ? Optional.empty() : Optional.of(this.chain.steps().get(this.selected));
    }
}
