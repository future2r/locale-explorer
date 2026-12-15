# Locale Explorer

A desktop application for exploring how Java localizes dates, times, numbers, currencies,
lists and other text. Pick a locale (and optionally a few more to compare against), a time
zone and some sample values, and see how the JDK formats them, side by side.

![Locale Explorer: the date and time format styles of de-DE, en-US, ja-JP and ar-EG side by side](docs/screenshot.png)

> **Status:** all nine categories, the table export (Markdown, CSV) and packaging as a
> self-contained application work. Still open: an installer (needs the WiX Toolset) and a review
> of the Arabic and Chinese translations.

## Features

| Area | What is shown |
|---|---|
| **Locale** | BCP 47 tag, language, script, country, variant, display names, ISO 3 codes, Unicode extensions (`-u-ca`, `-u-nu`, `-u-fw`, `-u-rg`, `-u-cu`, `-u-cf`, `-u-tz`, and `-u-hc`, which the JDK ignores), `Locale.lookup` / `Locale.filter` against an Accept-Language string |
| **Date and time** | `DateTimeFormatter.ofLocalized…` in `SHORT`, `MEDIUM`, `LONG` and `FULL` with the resulting patterns, `ofLocalizedPattern` skeletons, month and weekday names (full, short, narrow, standalone), eras, AM/PM, day periods, legacy `SimpleDateFormat` for comparison |
| **Calendar and week** | `WeekFields` (first day of week, minimal days, week numbers), chronologies (ISO, Japanese, Thai Buddhist, Hijrah, Minguo) |
| **Time zones** | `ZoneId`, offsets, zone names in the `FULL`, `SHORT` and `NARROW` text styles and as pattern letters, upcoming DST transitions, the same instant in several zones |
| **Numbers** | Number, integer and percent formats, `CompactNumberFormat` (short and long), all `DecimalFormatSymbols`, alternative numbering systems, parsing |
| **Currency** | The locale's currency, symbol vs. code, display name, fraction digits, accounting format |
| **Lists and text** | `ListFormat` (standard, or, unit × full, short, narrow), `MessageFormat` and `ChoiceFormat`, `String.format`, locale-sensitive case mapping |
| **Sorting and text boundaries** | `Collator` with strengths and sample words, `BreakIterator` (characters, words, sentences, lines), `Normalizer` |
| **System** | Default locales per category, default time zone, locale providers, tzdata version (the CLDR version has no public API), number of available locales, an experiment that changes the JVM defaults |

Each result can be compared across several locales in separate columns. A collapsible panel
shows the Java code that produced the selected result, and the current table can be exported
as Markdown or CSV.

### User interface

- UI language: German, English, French, Spanish, Simplified Chinese and Arabic, switchable
  at runtime. This is independent of the locale being examined. Arabic mirrors the layout
  (right-to-left); code, locale tags, zone IDs and patterns stay left-to-right.
- Result cells use the text direction of the examined locale, not of the UI language.
- Light and dark theme, or follow the operating system setting.
- Language, theme and font size live in a drop-down settings panel.
- The sample instant is picked with a date picker and a time field; "Now" takes the current
  time once, "Live" keeps updating it every second.
- Scripts the default UI font cannot display on Windows (Ethiopic, Tifinagh, Adlam, Yi, …)
  are shown with a matching system font such as Ebrima or Microsoft Yi Baiti.
- Number formats can be tuned: minimum/maximum fraction digits, minimum integer digits,
  grouping, rounding mode and custom `DecimalFormat` patterns.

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
| `./mvnw -Ppackage package` | Runtime image (`target/image`), application folder (`target/dist/Locale Explorer`) and its ZIP |

On Windows use `mvnw.cmd` instead of `./mvnw`.

The picture at the top of this file is rendered without a window:
`./mvnw test -Dtest=ReadmeScreenshotTest -Dscreenshot=docs/screenshot.png`.

## Packaging

The application folder in `target/dist` (about 125 MB) is self-contained; no Java installation is
needed. Start it with `Locale Explorer/Locale Explorer.exe` on Windows, `Locale Explorer.app` on
macOS or `Locale Explorer/bin/Locale Explorer` on Linux. The same folder is zipped to
`target/locale-explorer-<version>-<platform>.zip`.

The JavaFX platform jars and the icon are chosen by OS profiles: Windows x64, Linux x64 and
ARM64, macOS x64 and ARM64. On other platforms the package profile stops with a message.
The release workflow packages on Windows x64 and Linux x64. The Linux application has not been started
yet, and packaging on Linux ARM64 and macOS has not been tried.

The runtime image explicitly includes `jdk.localedata`. Without it, `jlink` links only the
modules the code depends on directly, and the JDK knows just a handful of English locales.
`jdk.charsets` adds the less common charsets such as Big5, EUC-JP, ISO-2022-JP and the EBCDIC
code pages, so that the application also runs on systems with such a native encoding.

A Windows installer (`--type msi` or `exe`) additionally requires the
[WiX Toolset](https://wixtoolset.org/).

## Releases

A release is a commit whose POM carries the version without `-SNAPSHOT`, with a tag `vX.Y.Z` on it
(numbers only, as jpackage requires). The next commit moves on to the next `-SNAPSHOT` version.
The example releases `1.0.0` from an up-to-date `main` without local changes; the quotes are needed
in PowerShell.

1. Set the release version. The property `app.version` in `pom.xml` never has the suffix
   `-SNAPSHOT` and must already be the same version; if not, set it as in step 4.

   ```shell
   ./mvnw versions:set "-DnewVersion=1.0.0" "-DgenerateBackupPoms=false"
   ```

2. Check the build.

   ```shell
   ./mvnw verify
   ```

3. Commit and tag.

   ```shell
   git commit -am "Release 1.0.0"
   git tag v1.0.0
   ```

4. Set the next development version, check the build again and commit.

   ```shell
   ./mvnw versions:set "-DnewVersion=1.0.1-SNAPSHOT" "-DgenerateBackupPoms=false"
   ./mvnw versions:set-property "-Dproperty=app.version" "-DnewVersion=1.0.1" "-DgenerateBackupPoms=false"
   ./mvnw verify
   git commit -am "Start development of 1.0.1"
   ```

5. Push the branch and the tag.

   ```shell
   git push origin main v1.0.0
   ```

The tag starts the workflow `.github/workflows/release.yml`. It stops if the tag, the version of the
project and `app.version` differ. Otherwise it builds and tests the application with `-Ppackage` on
Windows (x64) and Linux (x64), and publishes a GitHub release with the two ZIPs
`locale-explorer-X.Y.Z-win.zip` and `locale-explorer-X.Y.Z-linux.zip`. They contain the application
folder described under [Packaging](#packaging) and are not signed.

Afterwards, complete the release notes on GitHub: the generated ones list only pull requests. If the
workflow fails because of the code or the configuration, fix it and release the next version instead
of moving the tag.

## Technology

- Java 27, JavaFX 27, FXML with controllers
- Current Java language features where they help; Markdown documentation comments (`///`)
- Java Platform Module System (`module-info.java`)
- Maven Wrapper; `exec-maven-plugin` for running, jlink and jpackage; Checkstyle for the code style
- Locale data: CLDR as bundled with the JDK
- No runtime dependencies besides JavaFX

## Coordinates

- groupId: `name.ulbricht`
- artifactId: `locale-explorer`
- base package: `name.ulbricht.locale.explorer`

## Icons

The application icon (a white globe on a blue rounded square with an amber "Aa" badge) is drawn
with Java2D by `tools/IconGenerator.java`, a single-file program outside the Maven sources (the
build neither compiles nor checks it). Run it from the project root with JDK 27 to regenerate all
icons:

```shell
java tools/IconGenerator.java
```

It overwrites:

- `src/main/resources/name/ulbricht/locale/explorer/icons/app-<size>.png`: the window icons in
  16, 20, 24, 32, 40, 48, 64, 128 and 256 pixels, set on every window by `AppIcons`;
- `src/packaging/windows/locale-explorer.ico`: the Windows icon for jpackage (16 to 256 pixels);
- `src/packaging/linux/locale-explorer.png`: the Linux icon for jpackage (256 pixels);
- `src/packaging/macos/locale-explorer.icns`: the macOS icon for jpackage (16 to 1024 pixels).

The letters of the badge are drawn as strokes, not with a font, so the generator gives the same
result on every system. The generated files are committed; never edit them by hand.

## License

[MIT License](LICENSE)
