# `:feature:transactions` — Transaction History, Quick Entry & Installment Confirmation

Independent feature module owning the searchable annual transaction log (`HistoryScreen`), single/installment entry modal (`QuickTransactionModal`), and installment paid-status confirmation sheet (`ConfirmInstallmentPaidBottomSheet`).

## Responsibilities

- Render `HistoryScreen` with full-text search (description or household member), transaction-type filter pills (`All`, `Inflows`, `Outflows`, `Brazil`), date-grouped transaction cards, and edit/delete actions.
- Render `QuickTransactionModal` supporting both single transactions (with optional subsequent-month replication for inflows/edits) and multi-month `1/N` installment contracts, category chip selection with bucket colors, and inline category creation handoff.
- Render `ConfirmInstallmentPaidBottomSheet` (and public `ConfirmInstallmentPaidSheetContent` for direct UI testing) to confirm marking/unmarking current-month installments as paid.
- Own `history_*`, `tx_modal_*`, `installment_confirm_*`, and `history_transactions_count` string/plural resources (EN & pt-BR).

## Dependencies & Boundaries

- **Plugins**: `finner.android.feature`.
- **Module dependencies**: Strictly `:core:model`, `:core:domain`, `:core:designsystem`, `:core:ui` (via convention plugin).
- **Must NOT depend on**:
  - Other `:feature:*` modules (`:feature:dashboard`, `:feature:goals`, `:feature:household`).
  - `:core:database`, `:core:data`, `:core:sync`, `:core:security`, Room, Firebase, or Navigation 3.

## Key Files

- `src/main/kotlin/com/lrds/finner/feature/transactions/HistoryScreen.kt`
- `src/main/kotlin/com/lrds/finner/feature/transactions/QuickTransactionModal.kt`
- `src/main/kotlin/com/lrds/finner/feature/transactions/ConfirmInstallmentPaidBottomSheet.kt`
- `src/main/res/values/strings.xml` & `src/main/res/values-pt-rBR/strings.xml`
- `src/main/res/values/plurals.xml` & `src/main/res/values-pt-rBR/plurals.xml`

## Patterns & Conventions

- **Reuse design-system primitives**: Use `FinnerFilterPill`, `FinnerSectionCard`, `bucketColorFor`, and `FinnerTheme.*` from `:core:designsystem` rather than duplicating local styling components.
- **Public testable sheet content**: Keep `ConfirmInstallmentPaidSheetContent` `public` so instrumented UI tests in `:app` can verify sheet semantics without launching a full `ModalBottomSheet` window.
- **Exact cents parsing**: Parse decimal user input strictly via `CurrencyConverter.parseToCents(...)` before dispatching callbacks.
- **Localization**: Reference feature strings via local `R` and shared strings via `com.lrds.finner.core.ui.R as CoreUiR`; maintain 100% EN / pt-BR parity.

## Verification

```bash
./gradlew :feature:transactions:compileDebugKotlin :feature:transactions:lintDebug
```
