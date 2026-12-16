package name.ulbricht.pixelmatrix.engine;

/// The available ways to calculate.
public enum EngineType {

    /// Plain Java, always available.
    JAVA,

    /// The Vector API of the JDK; needs the optional module `jdk.incubator.vector`.
    VECTOR;

    private static final String VECTOR_MODULE = "jdk.incubator.vector";

    /// {@return whether this engine can be used in the running JVM}
    public boolean isAvailable() {
        return this == JAVA || ModuleLayer.boot().findModule(VECTOR_MODULE).isPresent();
    }

    /// {@return a new engine of this type}
    ///
    /// @throws IllegalStateException if this type is not available
    public Engine create() {
        if (!isAvailable()) {
            throw new IllegalStateException("The module " + VECTOR_MODULE + " is missing");
        }
        return switch (this) {
            case JAVA -> new JavaEngine();
            case VECTOR -> new VectorEngine();
        };
    }

    /// {@return the fastest available type}
    public static EngineType preferred() {
        return VECTOR.isAvailable() ? VECTOR : JAVA;
    }
}
