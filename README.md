# Pixel Matrix

A desktop laboratory for image matrices, built with Java 27 and JavaFX 27: stack convolution and color matrices on
an image, change any number and see the effect.

![Pixel Matrix: the sample landscape with the preset Comic, the matrix of its first step and the pixel lens](docs/screenshot.png)

## Matrices

| Step | Calculation per color channel |
|---|---|
| Convolution (3×3, 5×5, 7×7) | sum of (neighbor × matrix value) / divisor + offset |
| Gradient | two convolutions x and y, combined as √(x² + y²) / divisor |
| Color | new R, G, B = 3×3 matrix × old R, G, B + offset column |

The matrix lies on the pixels exactly as written; it is not mirrored first. Each result is limited to 0–255, mixed
with the input according to the strength of the step, and rounded before the next step uses it. Alpha never changes.

## Files

- JPEG and BMP put transparent images on white. GIF keeps at most 256 colors and makes partly transparent pixels
  completely transparent, WBMP keeps only black and white.
- EXIF data is ignored and not saved, so photos marked as rotated appear unrotated. Of several images in a file, only
  the first one is opened.

## Presets

A preset is a step or a chain. The previews in the library use a small copy of the image, so matrices reach further there
than in the full size. Own presets are stored as one JSON file each in `%APPDATA%\Pixel Matrix` (Windows),
`~/Library/Application Support/Pixel Matrix` (macOS) or `~/.config/pixel-matrix` (Linux):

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

## Requirements

JDK 27 as `JAVA_HOME` (Maven runs on it) and as a toolchain in `~/.m2/toolchains.xml` (compiling, tests, running and
packaging use it).

## Build and run

| Command | Result |
|---|---|
| `./mvnw verify` | Compiles (warnings are errors), checks the code style with Checkstyle, runs the tests, checks the Javadoc for completeness |
| `./mvnw compile exec:exec` | Starts the application |
| `./mvnw -Ppackage package` | Runtime image (`target/image`), application folder (`target/dist/Pixel Matrix`) and its ZIP |

## Releases

A release is a commit whose POM carries the version without `-SNAPSHOT`, with a tag `vX.Y.Z` on it (numbers only, as
jpackage requires). The property `app.version` never has the suffix and must already be the release version. To release
`1.0.0` from an up-to-date `main` without local changes (the quotes are for PowerShell):

```
./mvnw versions:set "-DnewVersion=1.0.0" "-DgenerateBackupPoms=false"
./mvnw verify
git commit -am "Release 1.0.0"
git tag v1.0.0
./mvnw versions:set "-DnewVersion=1.0.1-SNAPSHOT" "-DgenerateBackupPoms=false"
./mvnw versions:set-property "-Dproperty=app.version" "-DnewVersion=1.0.1" "-DgenerateBackupPoms=false"
git commit -am "Start development of 1.0.1"
git push origin main v1.0.0
```

The tag starts `release.yml`, which stops if the tag, the project version and `app.version` differ. It builds, tests
and publishes a GitHub release with unsigned ZIPs for Windows and Linux (x64). Afterwards, complete the release notes on
GitHub: the generated ones list only pull requests. If the workflow fails because of the code, fix it and release the
next version instead of moving the tag.

## License

[MIT License](LICENSE)
