# Pixel Matrix

Laboratory for image matrices (convolution, gradient, color) with Java 27 and JavaFX 27.
Features and current state: `README.md`.

## Build

- Maven Wrapper. Maven runs on JDK 27 (`JAVA_HOME`); compiling, tests, `exec:exec`,
  jlink and jpackage use the JDK 27 toolchain from `~/.m2/toolchains.xml`.
- `mvnw verify`: compiles with `-Xlint:all -Werror`, runs Checkstyle (`config/checkstyle/checkstyle.xml`,
  also on test code), all tests, and javadoc with doclint on the main code (every public and
  protected element needs a complete doc comment; warnings fail the build).
- `mvnw compile exec:exec`: starts the application.
- `mvnw -Ppackage package`: runtime image `target/image` (jlink), application folder `target/dist`
  (jpackage) and a ZIP of it.
- Project-specific values go into the POM's "Project" properties and the dependencies. All plugin
  and library versions are pinned as properties ("Libraries", "Plugins"); check for updates with `mvnw versions:display-plugin-updates versions:display-property-updates`.

## Rules

- Never start the application without asking first: it opens a window on the user's PC.
- Run `mvnw verify` before every commit and commit only if it passes. Then review the diff for
  leftovers (debug output, commented-out code, missing tests).
- Code, identifiers, Javadoc and all documentation are in English.
- Doc comments are Markdown only (`///`, JEP 467); never write `/** */`.
- Local variables use `var` wherever the type stays exactly the same (not with `null`, lambdas,
  array initializers, numeric widening or boxing).
- `final` wherever possible: local variables, parameters and catch parameters that are not reassigned. Every instance field is accessed with `this.` (Checkstyle enforces both).
- Entry point: `Main` in the root package only launches the application; the JavaFX application class is `<Name>App`.
- Settings are stored with `java.util.prefs` under the node `name/ulbricht/<artifactId>`; tests use the in-memory preferences factory.
- Text files follow `.editorconfig`.

## Project specifics

- Packages `matrix` (description of the steps), `engine` (calculation), `image` (files), `preset`, `settings` and `util`
  do not know JavaFX; `ArchitectureTest` checks this.
- `JavaEngine` and `VectorEngine` must deliver identical pixels: same order of additions, no fused
  multiply-add. `EngineTest` compares them.
- `VectorEngine` is the only class that uses `jdk.incubator.vector`. The module is optional
  (`requires static`); obtain engines through `EngineType`, which checks that it is present. The lint
  category `incubating` is switched off for it.
- The engines never hold a whole image as `float`; they convert a few rows at a time. An image of 24
  megapixels already takes 96 MB as `int`.
- Views follow MVVM: an FXML file, a `<Name>Controller` that only binds controls and forwards commands, and a
  `<Name>ViewModel` with state, logic and the texts made from them; it is tested without FXML. Dialogs belong to the
  controller. `ImageViewModel` is the view model of one opened image, `ImagePane` the control that shows it.
- Listeners on an `ObservableValue` use `subscribe`, not `addListener`; `ObservableList` listeners stay `addListener`.
- `ChainViewModel`, `StepViewModel` and `LensViewModel` follow the image in the front. Only `ImageViewModel` holds its
  chain; every change goes through its `ChainHistory`, so it can be undone.
- `Calculation` reuses the input of the selected step. A running calculation is always finished, then only the newest
  state is calculated: canceling it would freeze the image while a slider is dragged.
- `PixelTrace` repeats the calculation of the engines for one pixel; `CalculationTest` compares them.
- Numbers are read and written through `NumberText` only.
- `Threads` holds the executors of the view models. Tests create view models with `TestModels`, which never touches the
  presets of the user.
- Files are written with `AtomicFile`, so a failure keeps the old content. The window closes only after running saves.
- Thumbnails apply the presets to a reduced copy of the original (`LibraryViewModel`), not to the result of the chain.
- `ImageRenderer` scales the visible part of the image for the screen; JavaFX never gets the whole image.
  Positions in a `Viewport` are physical pixels of the screen.
- User interface texts are in `i18n/messages.properties` (English) and `messages_de.properties`; `MessagesTest` compares
  them. The tests run in English (`test.jvm.options`).
- Colors for the dark scheme are in the media query at the end of `MainView.css`. The gray around the image is the same
  in both schemes.
- `MainViewModel` stores every change of the view at once; only `WindowPlacement` waits until the window is closed.
- Look at the user interface without opening a window: `mvnw test -Dtest=MainViewTest -Dshots=<directory>`.
- Measure the speed with 24 megapixels: `mvnw test -Dtest=EngineBenchmark -Dbenchmark=true`. The target is
  under 150 ms for a chain of three steps.
- Number input follows the current locale, so the runtime image contains `jdk.localedata` for all locales.
- `PresetJson` is the only class that uses a JSON library (Jakarta JSON Processing with Eclipse Parsson). To do: replace
  it with the JSON API of the JDK (JEP 540) once the project uses a JDK that contains it.
- Tests need no display, as JavaFX runs on its headless platform; keep it that way.
- `docs/screenshot.png` (top of `README.md`) is generated by
  `mvnw test -Dtest=MainViewTest#writeReadmeScreenshot -Dscreenshot=docs/screenshot.png`; never edit it by hand.
  Generate it again after visible changes.
- Icons are generated by `java tools/IconGenerator.java`; never edit the PNG, ICO and ICNS files by hand.
- A tag `vX.Y.Z` starts `.github/workflows/release.yml`, which publishes a release; steps: "Releases" in `README.md`.
