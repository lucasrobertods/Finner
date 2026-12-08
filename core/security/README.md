# `:core:security` — Biometric Authentication & App Lock State Machine

Android library module encapsulating AndroidX BiometricPrompt hardware checks, biometric + device-credential authentication, and the inactivity-aware app lock state machine.

## Responsibilities

- Manage app lock lifecycle state (`isLocked`, `authError`, `shouldAutoPrompt`) in `AppLockController`:
  - Cold-start locking when biometric lock is enabled and available.
  - Background timestamp tracking and configurable auto-lock grace period (`AutoLockTimeout`: `IMMEDIATELY`, `1m`, `5m`, `15m`).
  - Safe fallback when biometrics/screen lock are unenrolled on the device.
- Wrap `androidx.biometric.BiometricManager` and `BiometricPrompt` in `BiometricAuthenticator`, supporting `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` and building the Android security enrollment `Intent` (`createSecuritySettingsIntent()`).
- Provide singleton `AppLockController` via Hilt `SecurityModule`.

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.hilt`.
- **Module dependencies**: `implementation(projects.core.model)`.
- **Must NOT depend on**:
  - Compose, `:core:ui`, `:core:designsystem`, `:core:database`, `:core:data`, `:core:sync`, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/security/AppLockController.kt`
- `src/main/kotlin/com/lrds/finner/core/security/BiometricAuthenticator.kt`
- `src/main/kotlin/com/lrds/finner/core/security/di/SecurityModule.kt`
- `src/test/kotlin/com/lrds/finner/core/security/SecurityAndAppLockTest.kt`

## Patterns & Conventions

- **Injectable clock for deterministic tests**: `AppLockController` takes `clockMillis: () -> Long` (defaulting to `SystemClock.elapsedRealtime()`) so timeout transitions are unit-tested without real sleeps.
- **No UI strings in security logic**: Map `BiometricPrompt` error codes to typed `AppLockError` sealed variants (`Cancelled`, `NotRecognized`, `Lockout`, `SystemError`) in `:core:model`; `:core:ui`'s `AppLockOverlay` translates them to localized resources.
- **Isolate `androidx.biometric` imports**: Keep all `BiometricManager` / `BiometricPrompt` APIs inside this module so `:app` only calls `BiometricAuthenticator`.

## Verification

```bash
./gradlew :core:security:testDebugUnitTest :core:security:lintDebug
```
