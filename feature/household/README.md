# `:feature:household` — Profile, Settings, Security Controls & Cloud Workspace Sync

Independent feature module owning the Profile & Settings tab (`ProfileScreen`) and the Household Sync / Firebase Auth workspace modal (`HouseholdSyncDialog`).

## Responsibilities

- Render `ProfileScreen` displaying household identity and sync badge (`Synced` / `Offline` / `Local Mode`), member entry visibility filter, Security & Privacy controls (biometric app lock, auto-lock timeout selector, Recents/screenshot privacy, hide balances), per-app language selector (`System Default`, `English`, `Português (Brasil)`), and one-tap Demo/Sample Budget loader & clearer.
- Render `HouseholdSyncDialog` allowing users to configure their display name, budget name, and shared workspace code, or sign in/out via Google Sign-In and Firebase Email/Password when Firebase is configured (or showing Local Mode guidance when unconfigured).
- Own `profile_*`, `sync_dialog_*`, and `auth_feedback_*` string resources (EN & pt-BR).

## Dependencies & Boundaries

- **Plugins**: `finner.android.feature`.
- **Module dependencies**: Strictly `:core:model`, `:core:domain`, `:core:designsystem`, `:core:ui` (via convention plugin).
- **Must NOT depend on**:
  - `:core:sync` (Firebase / Credential Manager), `:core:security` (BiometricPrompt), `:core:data`, `:core:database`, Navigation 3, or other `:feature:*` modules.

## Key Files

- `src/main/kotlin/com/lrds/finner/feature/household/ProfileScreen.kt`
- `src/main/kotlin/com/lrds/finner/feature/household/HouseholdSyncDialog.kt`
- `src/main/res/values/strings.xml` & `src/main/res/values-pt-rBR/strings.xml`

## Patterns & Conventions

- **Platform-free auth & security UI**: `ProfileScreen` and `HouseholdSyncDialog` never import Firebase SDKs or `androidx.biometric`. They render pure `:core:model` states (`CloudSyncState`, `HouseholdSession`, `AuthFeedback`, `SecurityPreferences`, `BiometricAvailability`, `AppLanguageOption`) and invoke callbacks wired by `:app` (`FinnerAppHost` + `MainActivity`).
- **Typed localized auth feedback**: Render `AuthFeedback` and `AuthFailureReason` sealed/enum states into localized string resources inside `HouseholdSyncDialog` instead of passing hardcoded English error messages from lower layers.
- **Design tokens & accessibility**: Consume `FinnerTheme.*` and `FinnerFilterPill` from `:core:designsystem`, preserve stable `testTag` attributes on settings controls, and keep `values/strings.xml` and `values-pt-rBR/strings.xml` in exact parity.

## Verification

```bash
./gradlew :feature:household:compileDebugKotlin :feature:household:lintDebug
```
