# Finner — Multi-Currency Annual & Monthly Financial Planner

**Finner** (`com.lrds.finner`) is an Android personal and household financial planning application designed for multi-currency (`EUR` € and `BRL` R$) annual and monthly budget management. It combines an **offline-first** local Room database with optional real-time Firebase Cloud Firestore synchronization so household members can plan monthly budgets, track expenses across currencies, manage installment contracts, protect sensitive financial screens with biometrics, and forecast financial goals.

---

## Key Features

- **Annual & Monthly Planning (`JAN`–`DEC`)**:
  - Interactive year selector in the top bar that starts on the current year, supports creating new years (replicating December's categories, exchange rate, and recurring inflows across January–December of the new year), and deleting years with a confirmation bottom sheet.
  - Capsule/pill monthly tabs with horizontal pager navigation, opening automatically on the current calendar month and persisting per-year visited months via DataStore + `SavedStateHandle`.
- **Multi-Currency (`EUR` € & `BRL` R$) & Per-Month Exchange Rate**:
  - Primary dashboard and all transaction/installment entries are tracked in Euro (`€`), with Brazilian Real (`R$`) used exclusively for Brazil category planned targets.
  - Inline editable exchange rate badge (`1 € = R$ 5,50` default) customizable per month.
  - Brazil category math: `Planned` in `R$`, `Actual` and `Available` in `€`, with `Available = (Planned / EUR rate) - Actual`.
- **Flexible Category Budgets & Color-Coded Envelopes**:
  - Default envelopes (**Bills**, **Reserve**, **Joint**, **Personal**) plus custom user-defined buckets, each with distinct visual colors across cards, badges, progress bars, and chips.
  - Category planned amounts support either a **fixed value** or a **percentage of planned inflows** (automatically recalculating whenever planned inflows change, with a live preview on create/edit).
  - Newly created categories automatically replicate to subsequent months; deleting a category also removes its entries and lets the user choose between deleting only the current month or all months and years.
- **Category Reconciliation (`PLANNED` × `ACTUAL` × `AVAILABLE`)**:
  - Categories are grouped into three sections with section-level totals:
    1. **Inflows (€)** — Cash inflows (without bucket association).
    2. **Outflows (€)** — Local Euro outflows.
    3. **Brazil (R$)** — Brazilian Real planned commitments reconciled against Euro entries.
  - All single entries and installment contracts are editable and deletable (with confirmation sheets) directly from category cards.
  - One-tap `+` quick-entry action on any category card opens the entry sheet pre-filled with that category.
- **Installment Contracts (`1/N`) with Per-Month Paid Tracking**:
  - Automatic projection of multi-month installment contracts (`1/3`, `2/3`, `3/3`, or ongoing loans like `53/360`) across months and years.
  - Installment contracts track paid status per month (`paid_months`), require confirmation to toggle during the **current calendar month**, and are counted toward **Actual** values only once marked as paid.
- **Financial Objectives & Completion Forecast**:
  - Short-, medium-, and long-term goals linked to a budget bucket (e.g., `Reserve`), aggregating bucket balances and forecasting completion month/year.
- **Security, Biometric App Lock & Localization**:
  - Optional biometric/device-credential app lock with configurable auto-lock timeout (`Immediately`, `1m`, `5m`, `15m`), Android Recents screenshot privacy (`FLAG_SECURE`), and instant dashboard balance masking.
  - Full English (`en`) and Brazilian Portuguese (`pt-BR`) localization with per-app language selection and strict compile-time Lint + unit-test key parity enforcement.
- **Household Cloud Sync & Authentication**:
  - Offline-first operation with optional real-time multi-device household sync powered by Firebase Authentication (Email/Password & Google Sign-In) and Cloud Firestore.
- **Tokenized Finner Design System & Jetpack Navigation 3**:
  - Revolut-inspired OLED dark and crisp neutral light themes aligned with the Stitch design system, exposed through `FinnerTheme` (`colors`, `spacing`, `sizes`, `radius`, `shapes`, `elevation`, `typography`, `numericStyles`), bundled **Plus Jakarta Sans** variable font with tabular numerals (`tnum, lnum`), contrast-tuned bucket palettes, ambient top gradient aura, auto-compacting floating bottom navigation dock, and dedicated `MonthDetailsScreen` drill-down. See [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md).
  - **Jetpack Navigation 3** (`androidx.navigation3`) multi-stack architecture with `@Serializable` type-safe `NavKey` routes (`Dashboard`, `MonthDetails`, `Goals`, `History`, `Profile`), directional transitions, native Predictive Back support, and independent per-tab state restoration.

---

## Multi-Module Architecture

Finner uses a **strictly layered, acyclic multi-module Gradle architecture** backed by an included `build-logic` composite build, **Hilt (`2.61`) with KSP (`2.3.6`)**, and pure Kotlin JVM domain modules. See the **[Architecture Decision Records (ADR) Index](docs/adr/README.md)** (starting with [ADR 0001](docs/adr/0001-multi-module-architecture-and-convention-plugins.md)) for the rationale and trade-offs behind Finner's core engineering, monetary, navigation, sync, and privacy decisions.

### Module Dependency Graph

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

### Project Structure

```text
Finner/
├── build-logic/convention/        # AGP 9 native Gradle convention plugins (finner.*)
├── app/                           # Thin Android shell: @HiltAndroidApp, MainActivity, AppModule, Navigation 3 host
├── core/
│   ├── model/                     # Pure JVM: domain models, enums, CurrencyConverter, LocaleFormatters
│   ├── domain/                    # Pure JVM: repository interfaces, ObserveMonthlyDashboardUseCase, DemoBudgetSeeder
│   ├── database/                  # Room v7 (FinnerDatabase, MIGRATION_6_7, @Entity, DAOs, EntityMappers, DatabaseModule)
│   ├── sync/                      # Firebase Auth, Credential Manager Google ID, FirestoreSyncDataSource, RemoteSyncSink
│   ├── data/                      # OfflineFirstFinanceRepository, DataStoreUserPreferencesRepository, DataModule
│   ├── security/                  # AppLockController, BiometricAuthenticator, SecurityModule
│   ├── designsystem/              # FinnerTheme tokens, bundled variable fonts, FinnerPrimitives, FloatingBottomNav
│   └── ui/                        # Shared UI: FinnerTopBar, ExchangeRateChip, ConfirmDeleteBottomSheet, AppLockOverlay, AppLocaleManager
├── feature/
│   ├── dashboard/                 # MonthlyDashboardViewModel (@HiltViewModel), MonthlyDashboardScreen, MonthDetailsScreen, controllers & dialogs
│   ├── goals/                     # GoalsScreen, GoalDialog
│   ├── transactions/              # HistoryScreen, QuickTransactionModal, ConfirmInstallmentPaidBottomSheet
│   └── household/                 # ProfileScreen, HouseholdSyncDialog
├── docs/
│   ├── BRANCH_PROTECTION.md       # GitHub `main` branch protection & required CI checks
│   ├── DESIGN_SYSTEM.md           # Design token catalog & M2 Konsist/Detekt conventions
│   └── adr/                       # Architecture Decision Records (see docs/adr/README.md)
```

### Module Documentation Index

Each module maintains its own `README.md` documenting responsibilities, allowed/forbidden dependencies, Hilt bindings, patterns, and verification commands:

| Module | Layer | README |
| :--- | :--- | :--- |
| `build-logic` | Build / Convention Plugins | [build-logic/README.md](build-logic/README.md) |
| `:app` | Application Shell & Navigation 3 | [app/README.md](app/README.md) |
| `:core:model` | Pure JVM Models & Formatting | [core/model/README.md](core/model/README.md) |
| `:core:domain` | Pure JVM Use Cases & Contracts | [core/domain/README.md](core/domain/README.md) |
| `:core:database` | Room v7 Persistence & Mappers | [core/database/README.md](core/database/README.md) |
| `:core:sync` | Optional Firebase Auth & Firestore | [core/sync/README.md](core/sync/README.md) |
| `:core:data` | Repositories & DataStore | [core/data/README.md](core/data/README.md) |
| `:core:security` | Biometric Lock & State Machine | [core/security/README.md](core/security/README.md) |
| `:core:designsystem` | `FinnerTheme` Tokens & Primitives | [core/designsystem/README.md](core/designsystem/README.md) |
| `:core:ui` | Shared Chrome, Privacy & i18n | [core/ui/README.md](core/ui/README.md) |
| `:feature:dashboard` | Dashboard, Details & Budget Controls | [feature/dashboard/README.md](feature/dashboard/README.md) |
| `:feature:goals` | Financial Goals & Forecasts | [feature/goals/README.md](feature/goals/README.md) |
| `:feature:transactions` | History & Quick Transaction Entry | [feature/transactions/README.md](feature/transactions/README.md) |
| `:feature:household` | Profile, Security Settings & Sync UI | [feature/household/README.md](feature/household/README.md) |

### `build-logic` Convention Plugins

| Convention Plugin | Purpose |
| :--- | :--- |
| `finner.jvm.library` | Pure Kotlin JVM library (Java 11, JUnit 4, `kotlinx-coroutines-test`). |
| `finner.android.application` | AGP 9 application (`compileSdk = 37`, `minSdk = 26`, `targetSdk = 37`, Java 11, strict i18n lint checks). |
| `finner.android.library` | AGP 9 Android library with shared SDK levels, Java 11, strict i18n lint checks, and test defaults. |
| `finner.android.compose` | Compose compiler plugin, Compose BOM, Material 3, tooling previews, and test manifest. |
| `finner.android.room` | Room runtime, Room KTX, and KSP annotation processor. |
| `finner.hilt` | Hilt KSP setup (`hilt-core` on JVM modules, `dagger.hilt.android.plugin` + `hilt-android` on Android modules). |
| `finner.android.feature` | Composes `android.library` + `android.compose` + `hilt` plus standard `:core:{model,domain,designsystem,ui}` and Compose ViewModel/Lifecycle deps. |

### Architectural Highlights
1. **Pure Domain & Persistence Isolation**:
   - `:core:model` and `:core:domain` are pure Kotlin JVM modules with zero Android/Room/Firebase dependencies. Room `@Entity` models and bidirectional mappers stay encapsulated in `:core:database`.
2. **Single Source of Truth (Offline-First)**:
   - All UI streams originate from **Room** (`FinnerDatabase`, v7) via Kotlin `Flow`s. Writes persist immediately to Room with `SyncStatus.PENDING_UPLOAD` and push asynchronously to Cloud Firestore (`FirestoreSyncDataSource`) via the decoupled `RemoteSyncSink` contract.
3. **Exact Monetary Arithmetic**:
   - All monetary values (`plannedAmountCents`, `amountCents`, `monthlyAmountCents`, `targetAmountCents`) are stored and calculated as 64-bit integers (`Long`) representing minor units (cents/centavos) to avoid floating-point rounding drift.
4. **Feature Independence**:
   - Every `:feature:*` module compiles independently and depends strictly on `:core:{model,domain,designsystem,ui}` — never on sibling features, Room, or Firebase.
5. **Architecture Decision Records (`docs/adr/`)**:
   - Key engineering, data-modeling, navigation, FX, and privacy decisions are documented in [`docs/adr/README.md`](docs/adr/README.md).

---

## Android Technologies & Libraries Used

| Category | Technology / Library | Version / Details |
| :--- | :--- | :--- |
| **Language** | **Kotlin** | `2.2.10` (Coroutines, `Flow`, `StateFlow`) |
| **Build System** | **AGP 9**, **Gradle 9**, **KSP** & **`build-logic`** | AGP `9.4.1` (built-in Kotlin), KSP `2.3.6`, Version Catalog (`libs.versions.toml`), Type-Safe Project Accessors, Configuration Cache & Parallel builds |
| **Dependency Injection** | **Dagger Hilt (KSP)** | Hilt `2.61`, `androidx.hilt:hilt-lifecycle-viewmodel-compose:1.4.0` |
| **SDK Levels** | **Android SDK** | `minSdk = 26` (Android 8.0), `targetSdk = 37`, `compileSdk = 37` |
| **UI Toolkit** | **Jetpack Compose** & **Material Design 3** | Compose BOM `2026.02.01`, `activity-compose:1.10.1`, `HorizontalPager`, `ModalBottomSheet`, `NestedScrollConnection`, bundled variable fonts (`Plus Jakarta Sans`) |
| **Navigation** | **Jetpack Navigation 3** & **Kotlinx Serialization** | `navigation3-runtime:1.0.1`, `navigation3-ui:1.0.1`, `lifecycle-viewmodel-navigation3:2.10.0`, `kotlinx-serialization-core:1.9.0` |
| **Architecture & Lifecycle** | **AndroidX Lifecycle & ViewModel** | `2.10.0` (`lifecycle-viewmodel-compose`, `collectAsStateWithLifecycle`, `dropUnlessResumed`) |
| **Local Persistence** | **Jetpack Room** & **DataStore** | Room `2.7.0` (`room-runtime`, `room-ktx`, KSP `room-compiler`), `datastore-preferences:1.1.7` |
| **Security & Biometrics** | **AndroidX Biometric** | `androidx.biometric:1.1.0` (`BiometricPrompt`, `BIOMETRIC_STRONG` + `DEVICE_CREDENTIAL`, `FLAG_SECURE`) |
| **Backend & Cloud Sync** | **Firebase (BOM `33.10.0`)** | **Cloud Firestore** (real-time household sync & `firestore.rules`) and **Firebase Authentication** |
| **Identity & Sign-In** | **AndroidX Credentials & Google ID** | `androidx.credentials:1.5.0`, `credentials-play-services-auth`, `com.google.android.libraries.identity.googleid:1.1.1` |
| **Concurrency** | **Kotlinx Coroutines** | `1.10.1` (`kotlinx-coroutines-core`, `kotlinx-coroutines-android`, `kotlinx-coroutines-play-services`) |
| **Testing** | **JUnit 4, Coroutines Test & Compose UI Test** | `junit:4.13.2`, `kotlinx-coroutines-test`, `androidx.test.ext:junit`, `espresso-core`, `ui-test-junit4` |
| **CI, Static Analysis & Security** | **GitHub Actions, Detekt, Konsist, Semgrep & Gitleaks** | `.github/workflows/ci.yml` (Gitleaks, Detekt, Android Lint, JVM/Android/Konsist tests, Debug APK build), `.github/workflows/semgrep.yml` (OWASP/Android SAST), and local `gitleaks` pre-commit hook |

---

## Quick Start (Zero-Config Offline Mode)

Finner builds and runs out of the box with **zero Firebase setup required**. When `app/google-services.json` is absent, the Google Services Gradle plugin is skipped automatically, `@FirebaseConfigured` resolves to `false`, and the app runs cleanly in **Local Mode** backed by Room.

1. **Clone, test & build**:
   ```bash
   git clone https://github.com/lucasrobertods/Finner.git
   cd Finner
   ./gradlew test testDebugUnitTest
   ./gradlew assembleDebug
   ```
2. **Explore with Sample Data (One Tap)**:
   - Open the **Profile** tab and tap **Load Sample Budget** under **Demo & Sample Data** to populate a realistic multi-currency (`EUR`/`BRL`) month with inflows, outflows, Brazil categories, active `1/N` installments, and bucket-linked goals.
   - Tap **Clear Sample** anytime to remove all demo records in one tap without affecting your own entries.

---

## Setup, Security & Testing

- **Optional Firebase Cloud Sync (Local Only)**:
  - Copy [`app/google-services.json.example`](app/google-services.json.example) to `app/google-services.json` (gitignored so API keys are never committed) and replace the placeholder values with your Firebase Android app config, then rebuild to enable Firebase Authentication and Cloud Firestore sync.
  - Copy [`.firebaserc.example`](.firebaserc.example) to `.firebaserc` (gitignored) and set your Firebase project ID before deploying Firestore rules or indexes. Firestore access is secured by [`firestore.rules`](firestore.rules).
- **CI Pipeline & Branch Protection**:
  - Every pull request to `main` uses [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md) and runs automated checks in [`.github/workflows/ci.yml`](.github/workflows/ci.yml) (Gitleaks secret scan, Detekt, Android Lint, JVM/Android/Konsist unit tests, and `assembleDebug` with the safe `app/google-services.json.example` fixture) alongside [`.github/workflows/semgrep.yml`](.github/workflows/semgrep.yml).
  - Recommended `main` branch protection ruleset and required checks are documented in [`docs/BRANCH_PROTECTION.md`](docs/BRANCH_PROTECTION.md).
- **Secret Scanning (`gitleaks`)**:
  - Install locally via `brew install gitleaks`.
  - The local `.git/hooks/pre-commit` hook runs `gitleaks git --staged --redact --no-banner` before every commit, complemented server-side by the `Gitleaks Secret Scan` CI job.
- **Vulnerability Reporting**:
  - Please report security vulnerabilities privately via GitHub Private Vulnerability Reporting — see [`SECURITY.md`](SECURITY.md).
- **Run All Unit Tests (JVM + Android modules)**:
  ```bash
  ./gradlew test testDebugUnitTest
  ```
- **Run Lint Across All Modules**:
  ```bash
  ./gradlew lintDebug
  ```
- **Assemble Debug & AndroidTest APKs**:
  ```bash
  ./gradlew assembleDebug assembleDebugAndroidTest
  ```

---

## License & Attributions

Copyright © 2026 Lucas Roberto dos Santos. **All rights reserved.**

This repository is publicly visible as a **source-available portfolio project** for portfolio review and educational inspection only. No rights are granted to copy, modify, redistribute, or use this software commercially or non-commercially without prior written permission. See [`LICENSE`](LICENSE) for full terms.

Bundled variable fonts (**Fraunces** and **Plus Jakarta Sans**, licensed under the **SIL Open Font License 1.1**) and major third-party open-source dependencies are attributed in [`NOTICE`](NOTICE).
