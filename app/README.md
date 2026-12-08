# `:app` — Application Shell & Navigation Host

Thin Android application shell that hosts the Hilt root graph, `MainActivity`, Navigation 3 multi-stack router, biometric lock lifecycle gate, and cross-feature modal orchestration.

## Responsibilities

- Initialize Dagger Hilt (`@HiltAndroidApp` on `FinnerApplication`) and bind build-time configuration (`@FirebaseConfigured Boolean` from `BuildConfig.FIREBASE_CONFIGURED` in `AppModule`).
- Host `MainActivity` (`@AndroidEntryPoint`, `FragmentActivity`) to handle edge-to-edge rendering, per-app locale wrapping (`AppLocaleManager.wrapContext`), `FLAG_SECURE` Recents/screenshot privacy, and biometric app lock orchestration.
- Define and coordinate top-level Navigation 3 routes (`FinnerRoutes.kt`), independent per-tab back stacks (`NavigationState.kt`, `Navigator.kt`), directional transitions (`FinnerTransitions.kt`), and screen/modal wiring (`FinnerAppHost.kt`).
- Keep zero-config offline builds working: conditionally apply `com.google.gms.google-services` only when `app/google-services.json` is present.
- Own cross-module integration tests (`LocalizationTest`, `PeriodSelectionPersistenceTest`, `FinnerNavigationTest`) and Compose UI instrumentation tests (`src/androidTest/`).

## Dependencies & Boundaries

- **Plugins**: `finner.android.application`, `finner.android.compose`, `finner.hilt`, `kotlin.serialization` (+ conditional `google.services`).
- **Module dependencies**: `:core:{model,domain,data,sync,security,designsystem,ui}` and `:feature:{dashboard,goals,transactions,household}`.
- **Must NOT contain**:
  - Business logic, monetary math, or use cases (put in `:core:domain` or `:core:model`).
  - Room entities/DAOs, repositories, or Firestore code (put in `:core:database`, `:core:data`, `:core:sync`).
  - Feature screens, feature ViewModels, or reusable UI components (put in `:feature:*`, `:core:ui`, or `:core:designsystem`).
  - Manual DI containers (use Hilt `@Module` bindings in owning modules).

## Key Files

- `src/main/java/com/lrds/finner/FinnerApplication.kt` — `@HiltAndroidApp` entry point.
- `src/main/java/com/lrds/finner/MainActivity.kt` — `@AndroidEntryPoint`, obtains `MonthlyDashboardViewModel` via `hiltViewModel()`, manages biometric lock & `FLAG_SECURE`.
- `src/main/java/com/lrds/finner/di/AppModule.kt` — Provides `@FirebaseConfigured Boolean`.
- `src/main/java/com/lrds/finner/ui/navigation/FinnerRoutes.kt` — `@Serializable` Navigation 3 `NavKey` routes, `TOP_LEVEL_DESTINATIONS`, and `TOP_LEVEL_NAV_ITEMS`.
- `src/main/java/com/lrds/finner/ui/navigation/NavigationState.kt` & `Navigator.kt` — Multi-stack Navigation 3 state holder and reselect event emitter.
- `src/main/java/com/lrds/finner/ui/navigation/FinnerTransitions.kt` — Tab Shared-Axis/Fade-Through and detail slide/predictive-back transition specs.
- `src/main/java/com/lrds/finner/ui/navigation/FinnerAppHost.kt` — Composes `FinnerFloatingScaffold`, `NavDisplay`, shared top bar, and cross-feature bottom sheets/dialogs.

## Resources & Localization

- Owns only app-shell strings (`app_name`, `nav_*`, `delete_*`, `installment_toggle_restricted_*`, `biometric_prompt_*`, `dashboard_hide/show_balances_cd`) in `values/strings.xml` and `values-pt-rBR/strings.xml`.
- `LocalizationTest` enforces 100% EN / pt-BR parity and **zero duplicate resource keys** across every localized module in the repository.

## Verification

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```
