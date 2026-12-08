# ADR 0001: Multi-Module Gradle Architecture with Convention Plugins and Hilt DI

- **Status**: Accepted
- **Date**: 2026-12-08
- **Ticket**: LUC-20

---

## Context

Finner began as a single-module `:app` Android project. As the codebase grew to encompass a custom Material 3 design system, offline-first Room persistence, DataStore preferences, optional Firebase Auth + Firestore cloud sync, biometric app lock, Navigation 3 multi-stack routing, and four user-facing product areas (dashboard, goals, transactions, household), several scalability limitations emerged:

1. **Build coupling**: Changing a single UI screen forced recompilation of Room KSP processors, Firebase dependencies, and all unrelated feature screens.
2. **Boundary erosion**: UI composables and domain use cases directly referenced Room `@Entity` classes (`CategoryEntity`, `TransactionEntity`, `GoalEntity`, `InstallmentContractEntity`), coupling domain logic and UI state to database persistence annotations.
3. **Manual DI boilerplate**: `AppContainer` manually instantiated databases, DAOs, repositories, sync sources, and ViewModel factories inside `:app`, making feature-scoped dependency wiring brittle as new modules are added.
4. **Duplicated Gradle configuration**: Without convention plugins, adding new modules would copy-paste AGP 9 SDK settings, Java 11 targets, strict i18n lint checks, Compose BOM dependencies, Room KSP setup, and Hilt KSP setup across every `build.gradle.kts`.

---

## Decision

We refactor Finner into a **strictly layered, acyclic multi-module Gradle architecture** using an included `build-logic` composite build for convention plugins, **Hilt (`2.61`) with KSP (`2.3.6`)** for dependency injection, and pure Kotlin JVM modules for the domain layer.

### 1. Module Topology & Dependency Graph

```mermaid
flowchart TD
    app[":app<br/>(Navigation 3 shell, Hilt root,<br/>MainActivity, zero-config Firebase flag)"]

    subgraph Features["Independent Feature Modules"]
        feat_dash[":feature:dashboard"]
        feat_goals[":feature:goals"]
        feat_tx[":feature:transactions"]
        feat_house[":feature:household"]
    end

    subgraph CoreUI["Core UI & Design System"]
        core_ui[":core:ui"]
        core_ds[":core:designsystem"]
    end

    subgraph CoreData["Core Data, Persistence & Security"]
        core_data[":core:data"]
        core_db[":core:database"]
        core_sync[":core:sync"]
        core_sec[":core:security"]
    end

    subgraph CoreJVM["Pure Kotlin JVM Core"]
        core_domain[":core:domain"]
        core_model[":core:model"]
    end

    app --> feat_dash
    app --> feat_goals
    app --> feat_tx
    app --> feat_house
    app --> core_data
    app --> core_sync
    app --> core_sec
    app --> core_ui
    app --> core_ds
    app --> core_domain
    app --> core_model

    feat_dash --> core_ui
    feat_dash --> core_ds
    feat_dash --> core_domain
    feat_dash --> core_model

    feat_goals --> core_ui
    feat_goals --> core_ds
    feat_goals --> core_domain
    feat_goals --> core_model

    feat_tx --> core_ui
    feat_tx --> core_ds
    feat_tx --> core_domain
    feat_tx --> core_model

    feat_house --> core_ui
    feat_house --> core_ds
    feat_house --> core_domain
    feat_house --> core_model

    core_ui --> core_ds
    core_ui --> core_model

    core_data --> core_db
    core_data --> core_sync
    core_data --> core_domain
    core_data --> core_model

    core_db --> core_model
    core_sync --> core_domain
    core_sync --> core_model
    core_sec --> core_model

    core_domain --> core_model
```

### 2. Architectural Rules & Boundaries

- **Pure Kotlin JVM core**: `:core:model` and `:core:domain` use `org.jetbrains.kotlin.jvm` (no Android SDK, no Room, no Firebase, no Compose). They compile and run unit tests directly on the JVM.
- **Database isolation**: Room `@Entity`, `@Dao`, `@Database`, migrations (`MIGRATION_6_7`), and bidirectional mappers (`EntityMappers.kt`) live strictly inside `:core:database`. Neither `:core:domain` nor any `:feature:*` module imports `androidx.room.*`.
- **Decoupled cloud sync**: `:core:sync` defines a `RemoteSyncSink` interface instead of depending on `:core:database`. `:core:data`'s `OfflineFirstFinanceRepository` implements `RemoteSyncSink` and bridges Firestore snapshots into Room. Zero-config offline builds remain intact via a `@FirebaseConfigured Boolean` Hilt qualifier bound in `:app` from `BuildConfig.FIREBASE_CONFIGURED`.
- **Feature independence**: `:feature:dashboard`, `:feature:goals`, `:feature:transactions`, and `:feature:household` depend **only** on `:core:model`, `:core:domain`, `:core:designsystem`, and `:core:ui`. Feature modules never depend on each other, `:core:data`, `:core:database`, `:core:sync`, or `:core:security`.
- **Type-safe project accessors**: Enabled via `enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")` in `settings.gradle.kts` (`projects.core.domain`, `projects.feature.dashboard`, etc.).
- **Module-owned resources with zero duplicates**: Each UI/feature module owns its own `values/strings.xml` and `values-pt-rBR/strings.xml` (plus `plurals.xml` where applicable). Shared strings live in `:core:ui`; app-shell strings live in `:app`. A cross-module `LocalizationTest` enforces 100% EN / pt-BR key parity and zero duplicate resource keys across all modules.

### 3. `build-logic` Convention Plugins (AGP 9 Native)

All shared build configuration lives in `build-logic/convention/` and is registered via `gradle/libs.versions.toml`:

| Plugin ID | Alias | Responsibility |
| --- | --- | --- |
| `finner.jvm.library` | `libs.plugins.finner.jvm.library` | Pure Kotlin JVM library (Java 11, JUnit, `kotlinx-coroutines-test`). |
| `finner.android.application` | `libs.plugins.finner.android.application` | AGP 9 application (`compileSdk 37`, `minSdk 26`, `targetSdk 37`, Java 11, strict i18n lint errors, test deps). |
| `finner.android.library` | `libs.plugins.finner.android.library` | AGP 9 library (`compileSdk 37`, `minSdk 26`, Java 11, strict i18n lint errors, test deps). |
| `finner.android.compose` | `libs.plugins.finner.android.compose` | Compose compiler plugin + Compose BOM, Material 3, UI tooling & test manifest. |
| `finner.android.room` | `libs.plugins.finner.android.room` | Room runtime, Room KTX, and KSP compiler. |
| `finner.hilt` | `libs.plugins.finner.hilt` | KSP + `hilt-core` for JVM modules or `dagger.hilt.android.plugin` + `hilt-android` for Android modules. |
| `finner.android.feature` | `libs.plugins.finner.android.feature` | Composes `finner.android.library`, `finner.android.compose`, and `finner.hilt`, plus standard `:core:{model,domain,designsystem,ui}`, lifecycle, Hilt ViewModel Compose, icons, and coroutines dependencies. |

AGP 9's built-in Kotlin support is used across all Android modules (`org.jetbrains.kotlin.android` is never applied), preserving full Gradle Configuration Cache and parallel execution compatibility.

### 4. Dependency Injection Migration (Manual `AppContainer` → Hilt KSP)

- `@HiltAndroidApp` on `FinnerApplication` and `@AndroidEntryPoint` on `MainActivity`.
- `@HiltViewModel` on `MonthlyDashboardViewModel` (obtained in Compose via `androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()`), removing `android.content.Context` from the ViewModel completely.
- Module-scoped Hilt bindings:
  - `:app` → `AppModule` (`@FirebaseConfigured Boolean`)
  - `:core:database` → `DatabaseModule` (`FinnerDatabase` + 6 DAOs)
  - `:core:sync` → `SyncModule` (`HouseholdSessionRepository` → `HouseholdAuthManager`)
  - `:core:data` → `DataModule` (`FinanceRepository`, `UserPreferencesRepository`, `DataStore<Preferences>`)
  - `:core:security` → `SecurityModule` (`AppLockController`)

---

## Consequences

### Positive

- **Parallel & incremental builds**: Pure JVM modules and independent feature modules compile and test in parallel with Gradle Configuration Cache enabled.
- **Enforced architectural boundaries**: Compile-time module visibility prevents accidental coupling between features, UI, database entities, and Firebase SDKs.
- **Zero boilerplate for new features**: Future M4 features (e.g., `:feature:assistant`) require a 6-line `build.gradle.kts` applying `libs.plugins.finner.android.feature`.
- **Clean testing pyramid**: Domain and model tests run in milliseconds on the JVM without Android dependencies; repository, security, design-system, and controller tests live alongside their owning modules.

### Trade-offs

- **Mapping overhead**: `:core:database` maintains explicit mappers between Room `@Entity` records and pure domain models in `:core:model`.
- **Resource scoping**: Composables referencing shared UI strings explicitly alias `com.lrds.finner.core.ui.R as CoreUiR` alongside their own module's `R`.
- **KSP annotation processing**: Hilt KSP runs in modules applying `finner.hilt`; keeping `:core:model`, `:core:designsystem`, and `:core:ui` free of Hilt keeps their compile times minimal.
