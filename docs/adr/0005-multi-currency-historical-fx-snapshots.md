# ADR 0005: Multi-Currency Planning (`EUR` / `BRL`) and Per-Month Historical FX Snapshots

- **Status**: Accepted
- **Date**: 2026-12-08
- **Ticket**: LUC-21

---

## Context

Finner is built for cross-border personal and household budgeting—specifically earning and spending primarily in **Euro (`EUR` €)** while maintaining ongoing commitments, installments, and transfers in **Brazilian Real (`BRL` R$)**.

Naive multi-currency apps apply a single global "current exchange rate" across the entire ledger. That approach breaks financial history:

1. **Historical distortion**: Updating the `EUR -> BRL` rate from `5.50` to `6.20` in December would retroactively alter January's reconciled `Available` balance, `Falta / Sobra` net surplus, and annual reports.
2. **Mixed-currency reconciliation semantics**: For Brazil categories (`TransactionType.EXPENSE_BRAZIL`), users plan targets in `R$` (e.g., a Brazilian loan or family transfer of `R$ 1.100,00`), while actual outgoing transfers or card payments are frequently tracked in `€` (or `R$`), and household cash-flow totals (`Total Outflows`, `Falta / Sobra`, bucket summaries) must roll up cleanly into the base currency (`EUR`).
3. **Offline reliability**: Users must be able to plan future months and reconcile past months without depending on a live external FX API.

---

## Decision

We model exchange rates as **per-month historical snapshots (`ExchangeRate`)** keyed by `(year, month)` and reconcile all multi-currency math deterministically inside `ObserveMonthlyDashboardUseCase` using `CurrencyConverter`.

### 1. Per-Month Historical FX Snapshot Model

- **Local storage (`:core:database`)**: `ExchangeRateEntity` uses a composite primary key `(year, month)` storing `eurToBrlRate: Double`, `lastUpdatedDate: LocalDate`, `updatedByUserId: String`, and sync metadata.
- **Cloud storage (`:core:sync` & `firestore.rules`)**: Stored under `/households/{householdId}/exchange_rates/{YYYY_MM}` (e.g., `2026_01`), with `year` and `month` enforced immutable on update and `eurToBrlRate` bounded to `(0, 1000]`.
- **Fallback & Year Rollover**:
  - When no explicit rate exists for a given `(year, month)`, `ObserveMonthlyDashboardUseCase` falls back to `CurrencyConverter.DEFAULT_EUR_TO_BRL_RATE` (`5.50`).
  - When creating a new planning year (`addNextYear`), December's exchange rate (or the latest configured month's rate) is replicated as the initial snapshot for `JAN`–`DEC` of the new year, after which each month can diverge independently.
  - Editing a month's rate via `ExchangeRateChip` / `ExchangeRateDialog` mutates **only** that month's snapshot—past and future months remain untouched.

### 2. Currency Reconciliation Semantics (`EUR` Base + `BRL` Commitments)

- **Primary base currency (`EUR`)**: All top-level dashboard KPIs (`totalIncomeEurCents`, `totalLocalExpenseEurCents`, `totalBrazilExpenseEurCents`, `faltaSobraEurCents`, `plannedSpareCashEurCents`, and envelope summaries) are computed in `EUR` cents using that month's `eurToBrlRate`.
- **Brazil categories (`TransactionType.EXPENSE_BRAZIL`)**:
  - `Planned` (`previstoCents`) is stored and displayed in **`BRL` centavos** (or derived from `plannedPercentage` of planned monthly inflows converted to `BRL`).
  - `Actual` (`realizadoCents`) and `Available` (`disponivelCents`) are reconciled in **`EUR` cents**:
    $$\text{Available}_{\text{EUR}} = \left\lfloor \frac{\text{Planned}_{\text{BRL}}}{\text{rate}_{\text{EUR}\to\text{BRL}}} + 0.5 \right\rfloor - \text{Actual}_{\text{EUR}}$$
  - Paid installments and transactions in `BRL` or `EUR` are normalized through `CurrencyConverter.toEurCents(amountCents, currency, eurToBrlRate)` using the month's own FX snapshot.
- **Inflows (`INCOME`) and Local Outflows (`EXPENSE_LOCAL`)**:
  - Reconciled directly in the category's native currency (`EUR` by default) and normalized to `EUR` cents for section/dashboard totals.

---

## Alternatives Considered

1. **Single Global Exchange Rate Setting**:
   - *Rejected*: Mutating the current rate corrupts historical monthly balances and breaks auditability of past months.
2. **Per-Transaction FX Rate Column**:
   - *Rejected*: Adds friction to every manual transaction entry and complicates planned-vs-actual category reconciliation when a single category mixes planned `BRL` targets with multiple `EUR` transfers. (Per-transaction settled FX rates may still be added later as an optional override if live bank imports are introduced.)
3. **Mandatory Live FX API Fetch**:
   - *Rejected*: Violates offline-first operation and introduces third-party API dependency/rate-limit failure modes. Optional live FX refresh (pre-filling the current month's snapshot with user confirmation) can be layered cleanly on top of the `(year, month)` snapshot table without changing the domain model.

---

## Consequences

### Positive

- **Immutable financial history**: Adjusting this month's exchange rate never rewrites past months' budgets or balances.
- **Offline-first & fast**: Every month's dashboard is a pure, deterministic function of Room rows (`ObserveMonthlyDashboardUseCase.buildMonthlyDashboardData`), trivially testable on the JVM.
- **Simple mental model**: One inline-editable badge (`1 € = R$ 5,50`) per month makes FX assumptions transparent to household members.

### Trade-offs & Risks

- **Intra-month FX volatility**: Transactions settled on different days of the same month share that month's single snapshot rate; minor cent-level differences between bank settlement rate and monthly planning rate are accepted for planning simplicity.
- **Two-currency scope (`EUR` & `BRL`)**: `ExchangeRate` currently stores a single `eurToBrlRate` pair; expanding to arbitrary currency pairs in the future would require generalizing `(year, month)` to `(year, month, baseCurrency, quoteCurrency)`.
