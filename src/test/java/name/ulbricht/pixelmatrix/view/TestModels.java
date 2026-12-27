package name.ulbricht.pixelmatrix.view;

import java.nio.file.Path;
import java.util.concurrent.Executor;

import name.ulbricht.pixelmatrix.preset.BuiltInPresets;
import name.ulbricht.pixelmatrix.preset.Preset;
import name.ulbricht.pixelmatrix.preset.PresetLibrary;
import name.ulbricht.pixelmatrix.settings.Settings;

/// View models for the tests, which do their work at once unless told otherwise.
final class TestModels {

    private TestModels() {
    }

    /// Creates a view model whose own presets are in a subfolder.
    static MainViewModel create(final Path folder) {
        return create(folder, Runnable::run, Runnable::run);
    }

    static MainViewModel create(final Path folder, final Executor files, final Executor calculation) {
        return create(folder, files, calculation, Runnable::run);
    }

    static MainViewModel create(final Path folder, final Executor files, final Executor calculation,
            final Executor library) {
        return new MainViewModel(new Threads(files, calculation, library, Runnable::run), new Settings(),
                new PresetLibrary(folder.resolve("presets")));
    }

    /// The built-in preset with a name.
    static Preset preset(final String name) {
        return BuiltInPresets.all().stream().filter(preset -> preset.name().equals(name)).findFirst().orElseThrow();
    }
}
