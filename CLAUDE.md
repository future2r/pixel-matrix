# Pixel Matrix

Laboratory for image matrices (convolution, gradient, color) with Java 27 and JavaFX 27.

## Build

- Maven Wrapper. Maven runs on JDK 27 (`JAVA_HOME`); compiling, tests, `exec:exec`,
  jlink and jpackage use the JDK 27 toolchain from `~/.m2/toolchains.xml`.
- `mvnw verify`: compiles with `-Xlint:all,-incubating -Werror`, runs Checkstyle (`config/checkstyle/checkstyle.xml`,
  also on test code), all tests, and javadoc with doclint on the main code (every public and
  protected element needs a complete doc comment; warnings fail the build).
- `mvnw compile exec:exec`: starts the application.
- `mvnw -Ppackage package`: runtime image `target/image` (jlink), application folder `target/dist`
  (jpackage) and a ZIP of it.
- Project-specific values go into the POM's "Project" properties and the dependencies. All plugin
  and library versions are pinned as properties ("Libraries", "Plugins"); check for updates with
  `mvnw versions:display-plugin-updates versions:display-property-updates`.

## Rules

- Never start the application without asking first: it opens a window on the user's PC.
- Run `mvnw verify` before every commit and commit only if it passes. Then review the diff for
  leftovers (debug output, commented-out code, missing tests).
- Code, identifiers, Javadoc and all documentation are in English.
- Documentation describes the current state briefly: no history, no user manual, nothing the code already says.
- Doc comments are Markdown only (`///`, JEP 467); never write `/** */`.
- Local variables use `var` wherever the type stays exactly the same (not with `null`, lambdas,
  array initializers, numeric widening or boxing).
- `final` wherever possible: local and pattern variables, parameters and catch parameters that are not reassigned. Every
  instance field is accessed with `this.` (Checkstyle enforces both).
- Entry point: `Main` in the root package only launches the application; the JavaFX application class is `<Name>App`.
- Settings are stored with `java.util.prefs` under the node `name/ulbricht/<artifactId>`; tests use the
  in-memory preferences factory.
- Text files follow `.editorconfig`.

## Project specifics

### Architecture

- Packages `matrix` (description of the steps), `engine` (calculation), `image` (files), `preset`, `settings` and `util`
  do not know JavaFX; `ArchitectureTest` checks this.
- Views follow MVVM: an FXML file, a `<Name>Controller` that only binds controls, forwards commands and shows dialogs,
  and a `<Name>ViewModel` with state, logic and texts, which is tested without FXML. `ImageViewModel` belongs to one
  opened image, shown by `ImagePane`; the view models of chain, step and lens follow the image in the front.
- Controls, their fixed properties and event handlers belong in FXML, also for components such as `ImagePane`, tabs and
  list cells: `Fxml` loads `<Class>.fxml` with the component as root (`fx:root`) and controller. Only controls whose
  number depends on data (matrix fields, lens cells, recent files) and the standard dialogs are created in code.
- Only `ImageViewModel` holds the chain; every change goes through its `ChainHistory`, so it can be undone.
- Listeners on an `ObservableValue` use `subscribe`, not `addListener`; `ObservableList` listeners stay `addListener`.
- `Threads` holds the executors of the view models. Files are written with `AtomicFile`, so a failure keeps the old
  content, and counted by `RunningSaves`: the window closes only after running saves.
- Numbers are read and written through `NumberText` only.
- `PresetJson` is the only class that uses a JSON library (Jakarta JSON Processing with Eclipse Parsson). To do: replace
  it with the JSON API of the JDK (JEP 540) once the project uses a JDK that contains it.

### Calculation and drawing

- A matrix lies on the pixels as written; it is not mirrored first. Each result is limited to 0–255, mixed with the input
  by the strength of the step and rounded before the next step uses it. Alpha never changes.
- EXIF data is ignored and not saved; of several images in a file, only the first one is opened.
- `JavaEngine` and `VectorEngine` must deliver identical pixels: same order of additions, no fused multiply-add.
  `PixelTrace` repeats their calculation for one pixel. `EngineTest` and `CalculationTest` compare them.
- `VectorEngine` is the only class that uses `jdk.incubator.vector`. The module is optional (`requires static`); obtain
  engines through `EngineType`, which checks that it is present.
- The engines never hold a whole image as `float`, only a few rows: 24 megapixels already take 96 MB as `int`.
- A running calculation is always finished, then only the newest state is calculated: canceling it would freeze the
  image while a slider is dragged. `Calculation` reuses the input of the selected step.
- `ImageRenderer` scales the visible part of the image for the screen; JavaFX never gets the whole image.
  Positions in a `Viewport` are physical pixels of the screen.
- The target is under 150 ms for three steps on 24 megapixels: `mvnw test -Dtest=EngineBenchmark -Dbenchmark=true`.

### User interface

- Texts are in `i18n/messages.properties` (English) and `messages_de.properties`; `MessagesTest` compares them.
- Number input follows the current locale, so the runtime image contains `jdk.localedata` for English and German.
- Colors for the dark scheme are in the media query at the end of `MainView.css`. The gray around the image is the same
  in both schemes.
- Look at it without opening a window: `mvnw test -Dtest=ScreenshotTest -Dshots=<directory>`.

### Tests and generated files

- Tests run in English on the headless platform of JavaFX (`test.jvm.options`) and need no display; keep it that way.
- Tests create view models with `TestModels`, which never touches the presets of the user.
- Never edit generated files by hand. `docs/screenshot.png`, again after visible changes:
  `mvnw test -Dtest=ScreenshotTest#writeReadmeScreenshot -Dscreenshot=docs/screenshot.png`. Icons:
  `java tools/IconGenerator.java`.
- A tag `vX.Y.Z` publishes a release; steps: "Releases" in `README.md`.
