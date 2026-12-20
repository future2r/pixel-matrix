package name.ulbricht.pixelmatrix.view;

import java.lang.module.ModuleDescriptor;
import java.util.Optional;

import name.ulbricht.pixelmatrix.Messages;

/// The texts of the dialog about the application: its version and the software it runs on.
final class AboutViewModel {

    private final String versionText;
    private final String javaText;
    private final String javaFxText;
    private final String systemText;

    /// Takes the values of the running application.
    AboutViewModel() {
        this(Optional.ofNullable(AboutViewModel.class.getModule().getDescriptor())
                        .flatMap(ModuleDescriptor::rawVersion),
                Runtime.version().toString(), System.getProperty("javafx.runtime.version"),
                System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("os.arch"));
    }

    /// Takes the given values.
    ///
    /// @param version   the version of the application; empty while it is being developed
    /// @param java      the version of Java
    /// @param javaFx    the version of JavaFX, or `null` if it is unknown
    /// @param osName    the name of the operating system
    /// @param osVersion the version of the operating system
    /// @param osArch    the architecture of the processor
    AboutViewModel(final Optional<String> version, final String java, final String javaFx, final String osName,
            final String osVersion, final String osArch) {
        this.versionText = version.filter(value -> !value.isBlank())
                .map(value -> Messages.format("about.version", value))
                .orElseGet(() -> Messages.format("about.developmentVersion"));
        this.javaText = java;
        this.javaFxText = javaFx == null || javaFx.isBlank() ? Messages.format("about.unknown") : javaFx;
        this.systemText = Messages.format("about.system.value", osName, osVersion, osArch);
    }

    /// {@return the version of the application, such as "Version 1.0.0"}
    String getVersionText() {
        return this.versionText;
    }

    /// {@return the version of Java}
    String getJavaText() {
        return this.javaText;
    }

    /// {@return the version of JavaFX}
    String getJavaFxText() {
        return this.javaFxText;
    }

    /// {@return the name, version and architecture of the operating system}
    String getSystemText() {
        return this.systemText;
    }
}
