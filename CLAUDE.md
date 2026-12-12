# HealthDataViewer

Android app (Kotlin, Jetpack Compose, Material 3) that displays Health Connect data read-only.

## Language conventions

- **Chat with the user:** German.
- **Git commit messages:** English.
- **Source code comments** (Kotlin, Java, XML, Gradle): English. This includes KDoc,
  log messages and exception messages.
- **User-visible texts:** never hard-coded in Kotlin/Java. Always use string resources.
- **`README.md`:** English. Update it with every user-visible change (feature list, the
  "Versions" section for the upcoming release).
- **`Sitzungsprotokoll.md`** (session log): German, quoting the developer's requests verbatim.

## String resources

- `app/src/main/res/values/strings.xml` holds the **English** texts. English is the default
  (neutral) language.
- `app/src/main/res/values-de/strings.xml` holds the **German** texts.
- Every new or changed string must be added to **both** files in the same change, with the same
  name and the same format arguments (`%1$s`, `%1$d` …). Do the same for `<plurals>`.
- Also put text fragments that are combined in code into resources, e.g. `%1$s – %2$s` or
  `%1$s km`. This lets each language control word order and spacing.
- Inside a `DrawScope` (Canvas) resources cannot be read. Resolve them beforehand in the
  composable with `stringResource(...)`.
- The per-app language setting (Android 13+) is generated from the `values-*` folders
  (`generateLocaleConfig` in `app/build.gradle.kts`, default locale in
  `app/src/main/res/resources.properties`). For an additional language, add a `values-xx` folder.

**Exception:** the debug-only data type check (`app/src/debug/…`, never shipped) is
developer-facing. Its texts are English and hard-coded, not resources.

## Building and testing

The project requires a full JDK 25 (with `jlink`) for the Gradle daemon. The Android Studio JBR
works. The Java runtime bundled with the VS Code Java extension does not, because it lacks
`jlink`. If Gradle picks the wrong one, pass the JDK explicitly:

```powershell
$jbr = "C:\Program Files\Android\Android Studio1\jbr"; $env:JAVA_HOME = $jbr
.\gradlew.bat :app:testDebugUnitTest :app:installDebug "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$jbr"
```

The debug build has two launcher entries. Start the main app directly with
`adb shell am start -n de.achalmgucker.healthdataviewer/.ui.MainActivity`.
