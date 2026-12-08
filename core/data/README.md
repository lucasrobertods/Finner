# `:core:data` — Offline-First Repositories & DataStore Preferences

Android library module implementing `:core:domain` repository interfaces by coordinating Room (`:core:database`), DataStore Preferences, and optional Cloud Firestore sync (`:core:sync`).

## Responsibilities

- Implement `FinanceRepository` via `OfflineFirstFinanceRepository` (also implementing `RemoteSyncSink`):
  - Serve all UI streams from Room (`Flow`) mapped cleanly to `:core:model` domain types.
  - Persist writes immediately to Room with `SyncStatus.PENDING_UPLOAD` and push asynchronously to Firestore when authenticated.
  - Handle cascading updates (percentage-based category recalculation when planned inflows change, multi-month category/inflow replication, year cloning from December, and demo data load/clear).
- Implement `UserPreferencesRepository` via `DataStoreUserPreferencesRepository`, persisting per-year last visited months and security/privacy toggles in Jetpack DataStore Preferences.
- Bind `DataStore<Preferences>`, `FinanceRepository`, and `UserPreferencesRepository` into Hilt `SingletonComponent` via `DataModule`.

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.hilt`.
- **Module dependencies**: `implementation(projects.core.model)`, `implementation(projects.core.domain)`, `implementation(projects.core.database)`, `implementation(projects.core.sync)`.
- **Must NOT depend on**:
  - Compose, `:core:designsystem`, `:core:ui`, `:core:security`, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/data/repository/OfflineFirstFinanceRepository.kt`
- `src/main/kotlin/com/lrds/finner/core/data/repository/DataStoreUserPreferencesRepository.kt`
- `src/main/kotlin/com/lrds/finner/core/data/di/DataModule.kt`
- `src/test/kotlin/com/lrds/finner/core/data/DataStoreUserPreferencesRepositoryTest.kt`

## Patterns & Conventions

- **Room as Single Source of Truth**: UI never reads directly from Firestore; Firestore snapshots merge into Room via `RemoteSyncSink` (`SyncStatus.SYNCED`) and Room `Flow`s notify observers automatically.
- **Map at the boundary**: Convert all Room entities via `toDomain()` / `toEntity()` inside `OfflineFirstFinanceRepository` before crossing into `:core:domain`.
- **Testable DataStore**: Inject `DataStore<Preferences>` into `DataStoreUserPreferencesRepository` so unit tests can back it with a `TemporaryFolder` `PreferenceDataStoreFactory` on the JVM.

## Verification

```bash
./gradlew :core:data:testDebugUnitTest :core:data:lintDebug
```
