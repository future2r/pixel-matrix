# Pixel Matrix

A desktop laboratory for image matrices, built with Java 27 and JavaFX 27: stack convolution and color matrices on
an image, change any number and see the effect.

**Current state:** images can be opened in tabs, moved and zoomed. The calculation works and is tested, but is not yet
connected to the user interface.

## Matrices

| Step | Calculation per color channel |
|---|---|
| Convolution (3×3, 5×5, 7×7) | sum of (neighbor × matrix value) / divisor + offset |
| Gradient | two convolutions x and y, combined as √(x² + y²) / divisor |
| Color | new R, G, B = 3×3 matrix × old R, G, B + offset column |

The matrix lies on the pixels exactly as written; it is not mirrored first. Each result is limited to 0–255, mixed
with the input according to the strength of the step, and rounded before the next step uses it. Alpha never changes.

Images are read from PNG, JPEG, GIF, BMP, TIFF and WBMP files.

Two engines calculate the same pixels: one in plain Java, one with the Vector API of the JDK. The Vector API is an
incubator module, so the JVM prints a warning at the start.

## Requirements

- JDK 27, with `JAVA_HOME` pointing to it: Maven runs on it.
- An entry for this JDK in `~/.m2/toolchains.xml`: compiling, testing, running and packaging use it.

  ```xml
  <toolchains>
      <toolchain>
          <type>jdk</type>
          <provides>
              <version>27</version>
          </provides>
          <configuration>
              <jdkHome>/path/to/jdk-27</jdkHome>
          </configuration>
      </toolchain>
  </toolchains>
  ```

Maven itself is provided by the Maven Wrapper.

## Build and run

| Command | Result |
|---|---|
| `./mvnw verify` | Compiles (warnings are errors), checks the code style with Checkstyle, runs the tests, checks the Javadoc for completeness |
| `./mvnw compile exec:exec` | Starts the application |
| `./mvnw -Ppackage package` | Runtime image (`target/image`), application folder (`target/dist/Pixel Matrix`) and its ZIP |

On Windows use `mvnw.cmd` instead of `./mvnw`.

## License

[MIT License](LICENSE)
