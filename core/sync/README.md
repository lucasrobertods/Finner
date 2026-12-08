# `:core:sync` — Optional Firebase Auth & Cloud Firestore Sync

Android library module encapsulating optional Firebase Authentication, AndroidX Credential Manager Google Sign-In, and real-time Cloud Firestore household synchronization.

## Responsibilities

- Implement `HouseholdSessionRepository` via `HouseholdAuthManager` (local workspace/profile persistence in `SharedPreferences`, Email/Password auth, Google ID token sign-in, and `CloudSyncState` reporting).
- Provide `GoogleIdTokenFetcher` wrapping AndroidX Credential Manager (`GetGoogleIdOption`) so ViewModels stay completely free of `android.content.Context`.
- Manage real-time Firestore collection snapshot listeners and background document upserts/deletes via `FirestoreSyncDataSource`.
- Define the `@FirebaseConfigured` Hilt qualifier so the app gracefully degrades to **Local Mode** (`CloudSyncState.LOCAL_ONLY_UNCONFIGURED`) whenever `app/google-services.json` is absent.
- Decouple Firestore ingestion from Room through the `RemoteSyncSink` interface (implemented by `:core:data`).

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.hilt`.
- **Module dependencies**: `implementation(projects.core.model)`, `implementation(projects.core.domain)`.
- **Must NOT depend on**:
  - `:core:database` (Room), `:core:data`, `:core:ui`, `:core:designsystem`, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/sync/FirebaseConfigured.kt` — `@Qualifier` annotation bound in `:app`'s `AppModule`.
- `src/main/kotlin/com/lrds/finner/core/sync/RemoteSyncSink.kt` — Callback contract for merging remote Firestore snapshots into local persistence.
- `src/main/kotlin/com/lrds/finner/core/sync/HouseholdAuthManager.kt` — `@Singleton` implementation of `HouseholdSessionRepository`.
- `src/main/kotlin/com/lrds/finner/core/sync/GoogleIdTokenFetcher.kt` — Activity-scoped Credential Manager helper for Google Sign-In.
- `src/main/kotlin/com/lrds/finner/core/sync/FirestoreSyncDataSource.kt` — `@Singleton` real-time Firestore listener & background pusher.
- `src/main/kotlin/com/lrds/finner/core/sync/di/SyncModule.kt` — Hilt `@Binds` for `HouseholdSessionRepository`.

## Patterns & Conventions

- **Zero-config safety**: Guard every `FirebaseApp` / `FirebaseAuth` / `FirebaseFirestore` call behind `@FirebaseConfigured Boolean` (or `runCatching { FirebaseApp.getInstance() }`) so builds without `google-services.json` never crash.
- **No direct Room access**: Deliver incoming remote documents exclusively through `RemoteSyncSink`; never import `androidx.room.*` here.
- **Keep secrets out of code**: Never hardcode API keys, OAuth client secrets, or project IDs; read Web Client ID from generated resources (`default_web_client_id`) or user input.

## Verification

```bash
./gradlew :core:sync:compileDebugKotlin :core:sync:lintDebug
```
