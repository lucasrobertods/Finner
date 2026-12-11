# `build-logic` — Gradle Convention Plugins

Composite build (`includeBuild("build-logic")`) that centralizes all shared Gradle, AGP 9, Kotlin, Compose, Room, and Hilt configuration for Finner.

## Responsibilities

- Define reusable convention plugins under `finner.*` so module `build.gradle.kts` files stay minimal (typically 3–25 lines).
- Enforce consistent SDK versions (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`), Java 11 bytecode targets, strict i18n Android Lint errors, and test defaults across every module.
- Maintain **AGP 9 built-in Kotlin** and **Gradle Configuration Cache** compatibility.

## Convention Plugins

| Plugin ID | Version Catalog Alias | Class | Purpose |
| :--- | :--- | :--- | :--- |
| `finner.jvm.library` | `libs.plugins.finner.jvm.library` | `JvmLibraryConventionPlugin` | Pure Kotlin JVM library (Java 11, JUnit 4, `kotlinx-coroutines-test`). |
| `finner.android.application` | `libs.plugins.finner.android.application` | `AndroidApplicationConventionPlugin` | AGP 9 application module with shared SDK, Java 11, strict i18n lint, and test defaults. |
| `finner.android.library` | `libs.plugins.finner.android.library` | `AndroidLibraryConventionPlugin` | AGP 9 Android library module with shared SDK, Java 11, strict i18n lint, and `AndroidJUnitRunner`. |
| `finner.android.compose` | `libs.plugins.finner.android.compose` | `AndroidComposeConventionPlugin` | Applies `org.jetbrains.kotlin.plugin.compose`, Compose BOM, Material 3, previews, and debug test manifest. |
| `finner.android.room` | `libs.plugins.finner.android.room` | `AndroidRoomConventionPlugin` | Applies KSP and adds `room-runtime`, `room-ktx`, and `ksp(room-compiler)`. |
| `finner.hilt` | `libs.plugins.finner.hilt` | `HiltConventionPlugin` | Applies KSP + `hilt-core` for JVM modules or `com.google.dagger.hilt.android` + `hilt-android` for Android modules. |
| `finner.android.feature` | `libs.plugins.finner.android.feature` | `AndroidFeatureConventionPlugin` | Composes `finner.android.library` + `finner.android.compose` + `finner.hilt`, plus `:core:{model,domain,designsystem,ui}`, Lifecycle, Hilt ViewModel Compose, Material Icons, and Coroutines. |
| `finner.detekt` | `libs.plugins.finner.detekt` | `DetektConventionPlugin` | Applies Detekt 2.0 (`dev.detekt`) with `io.nlopez.compose.rules:detekt`, shared `config/detekt/detekt.yml`, and Checkstyle XML / SARIF / HTML reports. |

## Shared Helpers

- `convention/src/main/kotlin/com/lrds/finner/buildlogic/ProjectExtensions.kt`:
  - `FinnerSdkConfig` (`COMPILE_SDK`, `MIN_SDK`, `TARGET_SDK`, `JAVA_VERSION`)
  - `FINNER_I18N_LINT_ERRORS`, `FINNER_SECURITY_LINT_ERRORS`, `FINNER_ACCESSIBILITY_LINT_ERRORS`
  - `configureCommonAndroid(...)` and `configureAndroidCompose(...)`

## Patterns & Rules

- **Never apply `org.jetbrains.kotlin.android`**: AGP 9 provides built-in Kotlin support for Android modules. Only pure JVM modules (`finner.jvm.library`) apply `org.jetbrains.kotlin.jvm`.
- **Use AGP 9 public DSL interfaces**: Configure `CommonExtension`, `ApplicationExtension`, and `LibraryExtension` with `compileSdk { version = release(...) }`.
- **Keep plugins Configuration-Cache safe**: Avoid capturing `Project` references inside task actions or reading runtime state eagerly when registering tasks.
- **Version catalog as single source of truth**: Read all library/plugin coordinates from root `gradle/libs.versions.toml` via `project.libs`.

## Verification

```bash
./gradlew help
```
