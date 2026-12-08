# `:feature:dashboard` — Monthly Dashboard, Month Details & Budget Controls

Independent feature module owning the primary monthly ledger experience, month-detail drill-down, `MonthlyDashboardViewModel`, period selection & installment-paid controllers, and budget configuration dialogs.

## Responsibilities

- Host `MonthlyDashboardViewModel` (`@HiltViewModel`) exposing immutable `MonthlyDashboardUiState`, coordinating `FinanceRepository`, `ObserveMonthlyDashboardUseCase`, `HouseholdSessionRepository`, and `UserPreferencesRepository`.
- Render `MonthlyDashboardScreen` (year/month horizontal pager, Actual Spare Cash hero card, quick actions, Budget Envelopes, Brazil Commitments with paid toggles, Categories Summary).
- Render `MonthDetailsScreen` (category reconciliation grouped by Inflows / Outflows / Brazil, bucket & type filtering, quick entry add, edit/delete actions).
- Host focused state controllers:
  - `PeriodSelectionController` — Cold-launch current calendar period, `SavedStateHandle` process-death restoration, and per-year visited month recall.
  - `InstallmentPaidToggleController` — Enforces current-calendar-month restriction and two-step confirmation before toggling installment paid state.
- Provide budget management modal sheets: `BucketDialog`, `CategoryDialog`, and `ExchangeRateDialog`.

## Dependencies & Boundaries

- **Plugins**: `finner.android.feature` (automatically provides `finner.android.library`, `finner.android.compose`, `finner.hilt`, `:core:{model,domain,designsystem,ui}`, Lifecycle, Hilt ViewModel Compose, Icons, Coroutines).
- **Module dependencies**: Strictly `:core:model`, `:core:domain`, `:core:designsystem`, `:core:ui` (via convention plugin).
- **Must NOT depend on**:
  - Other `:feature:*` modules (`:feature:goals`, `:feature:transactions`, `:feature:household`).
  - `:core:database`, `:core:data`, `:core:sync`, `:core:security`, Room, Firebase, or Navigation 3.

## Key Files

- `src/main/kotlin/com/lrds/finner/feature/dashboard/MonthlyDashboardViewModel.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/MonthlyDashboardScreen.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/MonthDetailsScreen.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/PeriodSelectionController.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/InstallmentPaidToggleController.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/BucketDialog.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/CategoryDialog.kt`
- `src/main/kotlin/com/lrds/finner/feature/dashboard/ExchangeRateDialog.kt`
- `src/main/res/values{,-pt-rBR}/{strings,plurals}.xml`
- `src/test/kotlin/com/lrds/finner/feature/dashboard/PeriodSelectionControllerTest.kt`
- `src/test/kotlin/com/lrds/finner/feature/dashboard/InstallmentPaidToggleTest.kt`

## Patterns & Conventions

- **No `Context` in ViewModels**: Keep `MonthlyDashboardViewModel` free of `android.content.Context`; pass Activity-scoped platform actions (like Google Credential Manager token fetching) as suspend lambdas from `:app`.
- **Navigation-agnostic scroll-to-top**: Screens accept `reselectEvents: Flow<Unit> = emptyFlow()` rather than importing Navigation 3 `NavKey` routes.
- **Design tokens & privacy**: Use `FinnerTheme.*` exclusively (no raw `.dp`/`.sp`/hex colors) and `formatDisplayAmount(...)` for all user-facing monetary values so balance hiding works automatically.
- **Localization**: Reference feature strings via local `R` and shared strings via `com.lrds.finner.core.ui.R as CoreUiR`; always update both `values/` and `values-pt-rBR/` in lockstep.

## Verification

```bash
./gradlew :feature:dashboard:testDebugUnitTest :feature:dashboard:lintDebug
```
