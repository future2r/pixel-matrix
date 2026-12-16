package name.ulbricht.pixelmatrix.preset;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import name.ulbricht.pixelmatrix.matrix.Chain;

/// A prepared step or chain with a name.
///
/// @param name  the name for the user
/// @param group the group it belongs to
/// @param chain its steps, at least one
/// @param file  the file of a preset of the user; empty for a built-in one
public record Preset(String name, Group group, Chain chain, Optional<Path> file) {

    /// The groups of presets.
    public enum Group {

        /// Single convolutions.
        CONVOLUTION,

        /// Steps that find edges.
        EDGES,

        /// Single color steps.
        COLOR,

        /// Several steps.
        CHAINS,

        /// The presets of the user.
        OWN
    }

    /// Checks the values.
    public Preset {
        Objects.requireNonNull(group);
        Objects.requireNonNull(file);
        if (name.isBlank()) {
            throw new IllegalArgumentException("A preset needs a name");
        }
        if (chain.steps().isEmpty()) {
            throw new IllegalArgumentException("A preset needs at least one step");
        }
    }
}
