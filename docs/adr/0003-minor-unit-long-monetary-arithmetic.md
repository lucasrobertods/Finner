# ADR 0003: Minor-Unit `Long` Monetary Arithmetic

- **Status**: Accepted
- **Date**: 2026-12-08
- **Ticket**: LUC-21

---

## Context

Finner aggregates hundreds of monthly transactions, planned category budgets, percentage-based budget targets, multi-year installment projections, and savings goals across `EUR` (€) and `BRL` (R$). Financial ledgers require exact, deterministic arithmetic:

- Binary floating-point types (`Float`, `Double`) cannot represent base-10 fractions such as `0.10` or `0.20` exactly (`0.1 + 0.2 == 0.30000000000000004`), causing cumulative rounding drift across category reconciliations (`Planned - Actual = Available`) and monthly net balance (`Falta / Sobra`) totals.
- Room (SQLite) and Cloud Firestore natively index and validate 64-bit signed integers (`INTEGER` / `int`), whereas `BigDecimal` requires string serialization and loses native numeric range comparisons and rules validation.

---

## Decision

All monetary amounts in Finner's domain models (`:core:model`), Room entities (`:core:database`), Firestore documents (`:core:sync` and `firestore.rules`), and UI state are represented and computed as **64-bit signed integers (`Long`) in currency minor units** (EUR cents and BRL centavos).

### Concrete Conventions

1. **Explicit `*Cents` Naming**:
   - Every monetary field carries an explicit `Cents` suffix to eliminate unit ambiguity at call sites:
     - `Category.plannedAmountCents: Long`
     - `Transaction.amountCents: Long`
     - `InstallmentContract.monthlyAmountCents: Long`
     - `Goal.targetAmountCents: Long`, `Goal.currentSavedCents: Long`
     - `MonthlyDashboardData` totals (`totalIncomeEurCents`, `faltaSobraEurCents`, `plannedSpareCashEurCents`, etc.)
2. **Boundary Conversion & Rounding (`CurrencyConverter`)**:
   - User decimal text input (`"125,50"` or `"125.50"`) is parsed at the UI boundary via `CurrencyConverter.parseToCents(input)` using `roundToLong()`.
   - Cross-currency FX conversions (`brlCentsToEurCents`, `eurCentsToBrlCents`) and percentage-based category targets (`plannedPercentage`) perform division/multiplication in floating-point only at the single conversion step and immediately round back to `Long` minor units via `roundToLong()` / `kotlin.math.round(...).toLong()`.
   - Display formatting (`CurrencyConverter.formatCents` / `formatCentsOrMask`) converts minor units to locale-aware currency strings strictly at presentation time.
3. **Firestore Schema Enforcement**:
   - `firestore.rules` enforces `is int` and explicit bounds (`0..100000000000` — up to 1 billion major units) on all `*Cents` fields, rejecting malformed floats or overflow payloads server-side.

---

## Alternatives Considered

1. **`Double` / `Float` Major Units**:
   - *Rejected*: Introduces IEEE-754 binary representation drift in sums and subtractions, producing off-by-one-cent reconciliation mismatches and fragile equality assertions in tests.
2. **`java.math.BigDecimal`**:
   - *Rejected*: Higher allocation overhead during frequent Compose recompositions and `Flow.combine` dashboard recalculations, requires custom Room `TypeConverter` string serialization (losing SQLite `SUM()` / numeric ordering), and cannot be validated as numeric ranges in `firestore.rules`.
3. **Inline Value Class Wrapper (`@JvmInline value class Money(val cents: Long, val currency: CurrencyCode)`)**:
   - *Deferred*: Multi-field value classes are not zero-allocation on the JVM yet, and single-field `MoneyCents(val value: Long)` still needs currency pairing. Adopting stronger type-safe wrappers at domain boundaries is tracked separately in `LUC-34` (API safety review).

---

## Consequences

### Positive

- **Exact ledger arithmetic**: Addition and subtraction of same-currency amounts are 100% exact with zero floating-point drift.
- **Native persistence & rules validation**: Maps directly to SQLite `INTEGER` and Firestore `int`, enabling fast queries, strict `firestore.rules` range checks, and compact serialization.
- **Zero-allocation performance**: Primitive `Long` values avoid heap allocations inside `ObserveMonthlyDashboardUseCase` and Compose lists.
- **Safe dynamic range**: `Long.MAX_VALUE` supports amounts up to ~92 quadrillion major units—well beyond any personal or household budget.

### Trade-offs & Risks

- **Two-decimal assumption**: Assumes all supported currencies (`EUR`, `BRL`) have 2 fractional digits (`10^2` minor units). Supporting zero-decimal (e.g., `JPY`) or three-decimal (e.g., `KWD`) currencies in the future will require storing currency exponent metadata alongside `CurrencyCode`.
- **Raw `Long` parameter swapping risk**: Without a typed `Money` wrapper, callers must be disciplined not to mix `EUR` and `BRL` cent values before passing through `CurrencyConverter` (mitigated by explicit `*EurCents` / `*BrlCents` naming and tracked for further hardening in `LUC-34`).
