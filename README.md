# Pixel Matrix

A desktop laboratory for image matrices, built with Java 27 and JavaFX 27: stack convolution and color matrices on
an image, change any number and see the effect.

![Pixel Matrix: the sample landscape with the preset Comic, the matrix of its first step and the pixel lens](docs/screenshot.png)

**Current state:** images can be opened in tabs, changed with a chain of steps or with presets, and saved. Version 1.0.0
is not released yet.

## Matrices

| Step | Calculation per color channel |
|---|---|
| Convolution (3×3, 5×5, 7×7) | sum of (neighbor × matrix value) / divisor + offset |
| Gradient | two convolutions x and y, combined as √(x² + y²) / divisor |
| Color | new R, G, B = 3×3 matrix × old R, G, B + offset column |

The matrix lies on the pixels exactly as written; it is not mirrored first. Each result is limited to 0–255, mixed
with the input according to the strength of the step, and rounded before the next step uses it. Alpha never changes.

## Files

- PNG, JPEG, GIF, BMP, TIFF and WBMP files are opened with the dialog, by dropping them on the window or from the list
  of the last ten files. The clipboard and three samples in the File menu are further sources.
- Saving writes the result of the chain in one of the same formats. The first time, a file name is asked for, so the
  original is not overwritten by accident.
- JPEG and BMP put transparent images on white. GIF keeps at most 256 colors, WBMP only black and white.

## Library

Presets are ready-made steps and chains: blur, sharpen, edges, colors, pencil drawing and more. Each one shows its
effect on a small copy of the current image, so matrices reach further there than in the full size. A double click,
`Enter` or dragging adds a preset to the chain.

Own presets are steps or chains of the current image, one JSON file each in `%APPDATA%\Pixel Matrix` (Windows),
`~/Library/Application Support/Pixel Matrix` (macOS) or `~/.config/pixel-matrix` (Linux). They can be exported and
imported:

```json
{
  "format": 1,
  "name": "Soft",
  "steps": [
    {
      "type": "convolution",
      "matrix": [[1, 2, 1], [2, 4, 2], [1, 2, 1]],
      "divisor": "auto",
      "offset": 0,
      "edge": "repeat",
      "strength": 0.5,
      "enabled": true
    }
  ]
}
```

A `gradient` has the matrices `horizontal` and `vertical` and a number as `divisor`; a `color` step has a 3×3 `matrix`
and three numbers as `offset`. Numbers may also be fractions as text, such as `"1/9"`.

## Laboratory

- **Chain:** the steps of the image, from top to bottom. The original is never changed, and each change takes effect
  at once.
- **Matrix:** numbers have the decimal separator of the system; fractions such as `1/9` are allowed. Invalid input is
  red and has no effect. The arrow keys move between the fields, the mouse wheel changes the number in the field with
  the focus by 1, with `Ctrl` by 0.1.
- **Pixel lens:** shows how the selected step calculates the pixel under the pointer.

| Input | Effect |
|---|---|
| Wheel, drag | zoom, move the image |
| Click | pin the pixel lens; `Esc` or another click on the pixel releases it |
| Hold `Space` | show the original; not while a text field or a button has the focus |
| `Ctrl+Z`, `Ctrl+Y` | undo, redo |
| `Ctrl++`, `Ctrl+-`, `Ctrl+0`, `Ctrl+1` | zoom in, out, fit to window, 100 % |
| `Ctrl+O`, `Ctrl+S`, `Ctrl+Shift+S`, `Ctrl+W` | open, save, save as, close the tab |
| `Ctrl+C`, `Ctrl+V` | copy the result, open the image from the clipboard; in text fields they work on the text |
| `F8`, `F9` | show or hide the library, the laboratory |

The View menu selects the color scheme (light, dark or like the system) and the engine; the status bar shows the time of
the last calculation. The view is stored: the place of the window, its areas, the color scheme, pixel grid and engine.
The texts are German on a German system, otherwise English.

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

The picture at the top of this file is generated without opening a window:
`./mvnw test -Dtest=MainViewTest#writeReadmeScreenshot -Dscreenshot=docs/screenshot.png`.

## Releases

A release is a commit whose POM carries the version without `-SNAPSHOT`, with a tag `vX.Y.Z` on it (numbers only, as
jpackage requires). The next commit moves on to the next `-SNAPSHOT` version. The example releases `1.0.0` from an
up-to-date `main` without local changes; the quotes are needed in PowerShell.

1. Set the release version. The property `app.version` in `pom.xml` never has the suffix `-SNAPSHOT` and must already
   be the same version; if not, set it as in step 4.

   ```
   ./mvnw versions:set "-DnewVersion=1.0.0" "-DgenerateBackupPoms=false"
   ```

2. Check the build.

   ```
   ./mvnw verify
   ```

3. Commit and tag.

   ```
   git commit -am "Release 1.0.0"
   git tag v1.0.0
   ```

4. Set the next development version and commit it.

   ```
   ./mvnw versions:set "-DnewVersion=1.0.1-SNAPSHOT" "-DgenerateBackupPoms=false"
   ./mvnw versions:set-property "-Dproperty=app.version" "-DnewVersion=1.0.1" "-DgenerateBackupPoms=false"
   git commit -am "Start development of 1.0.1"
   ```

5. Push the branch and the tag.

   ```
   git push origin main v1.0.0
   ```

The tag starts the workflow `.github/workflows/release.yml`. It stops if the tag, the version of the project and
`app.version` differ. Otherwise it builds and tests the application with `-Ppackage` on Windows (x64) and Linux (x64),
and publishes a GitHub release with the two ZIPs `pixel-matrix-X.Y.Z-win.zip` and `pixel-matrix-X.Y.Z-linux.zip`. The ZIPs
contain the application folder with its own Java runtime; nothing needs to be installed. They are not signed.

Afterwards, complete the release notes on GitHub: the generated ones list only pull requests. If the workflow fails
because of the code or the configuration, fix it and release the next version instead of moving the tag.

## Icons

The application icon (a matrix of colored pixels with the one in the center framed like in the pixel lens) is drawn by
`tools/IconGenerator.java`. Regenerate it from the project root with `java tools/IconGenerator.java` (JDK 27). It
overwrites the window icons `src/main/resources/name/ulbricht/pixelmatrix/icons/app-<size>.png` (16 to 256 pixels) and
the jpackage icons `src/packaging/windows/pixel-matrix.ico`, `src/packaging/linux/pixel-matrix.png` and
`src/packaging/macos/pixel-matrix.icns`.

## License

[MIT License](LICENSE)
