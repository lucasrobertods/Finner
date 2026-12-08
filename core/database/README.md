# `:core:database` — Offline-First Room Persistence

Android library module encapsulating all Jetpack Room database schema definitions, DAOs, migrations, TypeConverters, and mappers to/from `:core:model`.

## Responsibilities

- Host `FinnerDatabase` (currently schema version **7**, database file `"finner_2026.db"`) and incremental schema migrations (`MIGRATION_6_7`).
- Define Room `@Entity` tables (`CategoryEntity`, `TransactionEntity`, `InstallmentContractEntity`, `ExchangeRateEntity`, `GoalEntity`, `BudgetBucketEntity`) and `FinnerTypeConverters`.
- Expose 6 DAOs (`CategoryDao`, `TransactionDao`, `InstallmentContractDao`, `ExchangeRateDao`, `GoalDao`, `BudgetBucketDao`).
- Provide bidirectional mapping functions (`toDomain()` / `toEntity()`) in `EntityMappers.kt` so Room `@Entity` types never leak outside `:core:database` and `:core:data`.
- Bind `FinnerDatabase` and all 6 DAOs in Hilt `SingletonComponent` via `DatabaseModule`.

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.android.room`, `finner.hilt`.
- **Module dependencies**: `implementation(projects.core.model)`.
- **Must NOT depend on**:
  - `:core:domain`, `:core:data`, `:core:sync`, `:core:ui`, `:core:designsystem`, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/database/FinnerDatabase.kt` — Room DB v7 + `MIGRATION_6_7`.
- `src/main/kotlin/com/lrds/finner/core/database/entity/Entities.kt` — All 6 Room `@Entity` classes.
- `src/main/kotlin/com/lrds/finner/core/database/mapper/EntityMappers.kt` — `Entity ↔ Domain` mappers.
- `src/main/kotlin/com/lrds/finner/core/database/converter/FinnerTypeConverters.kt` — `LocalDate` & enum converters.
- `src/main/kotlin/com/lrds/finner/core/database/dao/*.kt` — All 6 Room DAOs.
- `src/main/kotlin/com/lrds/finner/core/database/di/DatabaseModule.kt` — Hilt `@Module` providing DB & DAOs.

## Patterns & Conventions

- **Strict entity isolation**: Never expose `@Entity` types to `:core:domain` or `:feature:*`. Always convert via `toDomain()` / `toEntity()` at the repository boundary in `:core:data`.
- **Safe migrations**: Preserve database filename `"finner_2026.db"` and always write explicit `Migration(from, to)` objects when bumping schema versions — never use `fallbackToDestructiveMigration()` in production.
- **Soft-delete & sync metadata**: Retain `isDeleted`, `updatedAtEpochMillis`, and `syncStatus` columns to support offline-first Firestore reconciliation.

## Verification

```bash
./gradlew :core:database:compileDebugKotlin :core:database:lintDebug
```
