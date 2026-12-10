# ADR 0002: Offline-First Architecture with Room Single Source of Truth and Optional Firestore Sync

- **Status**: Accepted
- **Date**: 2026-12-08
- **Ticket**: LUC-21

---

## Context

Finner is a personal and household financial planner used daily on mobile devices, including while commuting, traveling across borders (Europe / Brazil), or operating with intermittent connectivity. At the same time, couples and households want optional real-time multi-device synchronization without requiring every contributor or evaluator to provision a Firebase project just to build and run the app.

Key requirements and constraints:

1. **Instant local responsiveness**: Adding transactions, editing planned category budgets, or toggling installment paid status must update the UI immediately with zero network round-trip latency.
2. **Zero-config local mode**: Cloning the repository without `app/google-services.json` must compile, pass tests, and run cleanly as a fully functional local-first app.
3. **Decoupled persistence and sync layers**: Cloud sync SDKs (`FirebaseFirestore`, `FirebaseAuth`) must not leak into `:core:domain`, `:core:database`, or `:feature:*` modules.
4. **Safe multi-device convergence & deletion**: Concurrent edits or deletions across household devices must converge predictably without resurrecting deleted records.
5. **Tenant isolation**: Household cloud data must be strictly scoped to authenticated household members.

---

## Decision

We adopt an **offline-first architecture** where **Jetpack Room (`FinnerDatabase`) is the single source of truth** for all UI and domain reads, and **Firebase Cloud Firestore (`FirestoreSyncDataSource`) acts as an optional, asynchronous replication layer**.

```mermaid
flowchart LR
    UI[":feature:* UI & ViewModels"] -->|Observe Kotlin Flow| Repo["OfflineFirstFinanceRepository<br/>(:core:data)"]
    UI -->|Suspend Write| Repo
    Repo -->|Read/Write @Entity| Room["FinnerDatabase (Room v7)<br/>(:core:database)"]
    Repo -->|Async Push (best-effort)| Sync["FirestoreSyncDataSource<br/>(:core:sync)"]
    Sync -.->|Realtime SnapshotListener<br/>via RemoteSyncSink| Repo
    Sync <-->|Authenticated Household Docs| FS[("Cloud Firestore<br/>/households/{id}/*")]
```

### Key Design Mechanics

1. **Room as Single Source of Truth**:
   - Every reactive stream (`observeCategories`, `observeTransactionsForMonth`, `observeInstallmentContracts`, `observeExchangeRateForMonth`, `observeBudgetBuckets`, `observeGoals`) originates exclusively from Room DAOs in `:core:database` and is mapped to pure Kotlin models in `:core:model`.
   - Every write persists synchronously to Room first with `syncStatus = SyncStatus.PENDING_UPLOAD` and `updatedAtEpochMillis = System.currentTimeMillis()`, then attempts an asynchronous push via `FirestoreSyncDataSource`. On success, the local row is marked `SyncStatus.SYNCED`.
2. **Decoupled Inbound Sync (`RemoteSyncSink`)**:
   - `:core:sync` never depends on `:core:database`. Instead, it defines `RemoteSyncSink` (`onRemoteCategories`, `onRemoteTransactions`, etc.).
   - `OfflineFirstFinanceRepository` (`:core:data`) implements `RemoteSyncSink`, upserting incoming Firestore snapshots into Room with `SyncStatus.SYNCED`, which automatically triggers Room's `Flow` observers.
3. **Soft-Delete Tombstones & Last-Write-Wins (LWW) Metadata**:
   - Deletions set `isDeleted = true` and update `updatedAtEpochMillis` (with `SyncStatus.PENDING_DELETE`) rather than immediately hard-deleting synced rows, preventing offline clients from resurrecting records deleted on another device.
   - Room DAOs filter `is_deleted = 0` for active queries while retaining tombstones for sync propagation.
   - Incoming remote snapshots overwrite local rows via Room `upsertAll` (`OnConflictStrategy.REPLACE`), following a document-level Last-Write-Wins model keyed by client-generated UUIDs (`id`) or deterministic composite keys (`YYYY_MM` for `ExchangeRate`).
4. **Zero-Config Offline Builds**:
   - `:app` exposes `@FirebaseConfigured Boolean` via Hilt (`AppModule`), derived from `BuildConfig.FIREBASE_CONFIGURED` (set automatically in Gradle when `app/google-services.json` exists).
   - When `false`, `FirestoreSyncDataSource` short-circuits all Firestore calls cleanly and reports `CloudSyncState.LOCAL_ONLY_UNCONFIGURED`.
5. **Server-Side Tenant Isolation & Schema Validation**:
   - `firestore.rules` enforces default-deny outside `/households/{householdId}/**`, verifies `request.auth.uid in memberUids` on every read/write, validates exact allowed field sets (`hasOnlyAllowedFields`), immutable IDs, numeric bounds, and enum values on both `create` and `update`.

---

## Alternatives Considered

1. **Firestore-Only with Built-In Offline Persistence**:
   - *Rejected*: Couples UI/domain queries directly to Firebase SDK types, breaks zero-config builds when `google-services.json` is absent, limits complex local SQL aggregations and migrations, and makes deterministic JVM/Room testing significantly harder.
2. **Custom REST/GraphQL Backend + WorkManager Sync Queue**:
   - *Rejected*: Adds backend hosting, auth, and operational overhead disproportionate to a personal/household mobile app; Firestore provides real-time listeners and managed auth with zero server maintenance.
3. **Field-Level CRDTs / Operational Transformation**:
   - *Rejected*: Household budgets have low write contention (typically 1–2 users). Document-level LWW with soft-delete tombstones keeps the sync engine simple and auditable, though a dedicated `WorkManager` retry queue for `PENDING_UPLOAD` rows remains a clean future enhancement.

---

## Consequences

### Positive

- **Zero-latency UX**: All mutations reflect immediately in Compose via Room `Flow`s, regardless of network state.
- **Zero-config developer & reviewer experience**: `./gradlew test testDebugUnitTest assembleDebug` works out of the box without Firebase credentials.
- **Strict module isolation**: `:core:domain` and `:feature:*` have zero compile-time knowledge of Room or Firebase.
- **Defense-in-depth security**: Even if a client is modified, `firestore.rules` enforces household membership and field-level schema integrity.

### Trade-offs & Risks

- **Eventual retry gap for offline writes**: Currently, failed pushes remain marked `SyncStatus.PENDING_UPLOAD` in Room until a subsequent write or explicit reconciliation; adding a periodic/connectivity-triggered `WorkManager` flush of `PENDING_UPLOAD` / `PENDING_DELETE` rows is a planned hardening step.
- **Coarse conflict granularity**: Concurrent edits to different fields of the same document on two offline devices resolve at document granularity rather than per-field merge.
- **Tombstone accumulation**: Soft-deleted rows remain in SQLite/Firestore unless periodically compacted.
