# `:core:domain` — Repository Contracts & Business Use Cases

Pure Kotlin JVM module defining repository interfaces, reactive monthly budget reconciliation logic, and deterministic demo data seeding.

## Responsibilities

- Define domain-facing repository contracts implemented by `:core:data` and `:core:sync`:
  - `FinanceRepository` — CRUD, monthly/annual observation streams, year cloning/deletion, demo budget load/clear.
  - `UserPreferencesRepository` — Period navigation history and security/privacy preference streams.
  - `HouseholdSessionRepository` — Active household session, Firebase/Google auth, and sync state observation.
- Implement reactive multi-currency monthly reconciliation (`ObserveMonthlyDashboardUseCase`), reconciling `PLANNED × ACTUAL × AVAILABLE` across Inflows (€), Outflows (€), Brazil commitments (R$ → €), envelopes, and active `1/N` installments.
- Generate deterministic multi-currency sample datasets (`DemoBudgetSeeder`) using `demo_` ID prefixes so sample data can be reloaded or cleared without affecting user records.

## Dependencies & Boundaries

- **Plugins**: `finner.jvm.library`, `finner.hilt` (uses `hilt-core` + KSP for `@Inject` constructors without Android dependencies).
- **Module dependencies**: `api(projects.core.model)`.
- **Must NOT depend on**:
  - Android SDK (`android.*`), Jetpack Compose, Room (`:core:database`), DataStore (`:core:data`), Firebase (`:core:sync`), or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/domain/repository/FinanceRepository.kt`
- `src/main/kotlin/com/lrds/finner/core/domain/repository/UserPreferencesRepository.kt`
- `src/main/kotlin/com/lrds/finner/core/domain/repository/HouseholdSessionRepository.kt`
- `src/main/kotlin/com/lrds/finner/core/domain/usecase/ObserveMonthlyDashboardUseCase.kt`
- `src/main/kotlin/com/lrds/finner/core/domain/usecase/DemoBudgetSeeder.kt`
- `src/test/kotlin/com/lrds/finner/core/domain/FinanceDomainTest.kt`
- `src/test/kotlin/com/lrds/finner/core/domain/DemoBudgetSeederTest.kt`

## Patterns & Conventions

- **Pure business rules**: Extract pure calculation functions (like `ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData(...)`) so unit tests run directly on the JVM with zero mocking frameworks.
- **Brazil math invariant**: `Planned` is stored in `BRL` (centavos), `Actual` and `Available` are tracked in `EUR` (cents), and `Available = (Planned / eurToBrlRate) - Actual`.
- **Installment actuals invariant**: Installments count toward `Actual` totals **only** when `isPaidForMonth(year, month)` is `true`.
- **Constructor injection**: Annotate use cases with `@Inject constructor(...)` so Hilt provides them automatically without extra `@Provides` boilerplate.

## Verification

```bash
./gradlew :core:domain:test
```
