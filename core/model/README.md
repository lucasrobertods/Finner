# `:core:model` — Pure Domain Models & Formatting Primitives

Pure Kotlin JVM leaf module containing all shared domain data classes, enums, exact integer-cents currency conversion, and locale-aware formatters.

## Responsibilities

- Define immutable domain entities (`Category`, `Transaction`, `InstallmentContract`, `InstallmentMonthProjection`, `ExchangeRate`, `Goal`, `BudgetBucket`).
- Define aggregated dashboard view models (`MonthlyDashboardData`, `CategoryReconciliationRow`, `EnvelopeSummary`, `ActiveInstallmentItem`).
- Define session, authentication feedback, period preferences, and security state models (`HouseholdSession`, `GoogleIdTokenPayload`, `AuthFeedback`, `HouseholdAuthException`, `PeriodPreferences`, `SecurityPreferences`, `AppLockError`).
- Define shared enums (`CurrencyCode`, `TransactionType`, `EnvelopeType`, `GoalPriority`, `SyncStatus`, `CloudSyncState`, `AuthFailureReason`, `AutoLockTimeout`, `BiometricAvailability`, `AppLanguageOption`).
- Provide deterministic minor-unit (`Long` cents/centavos) currency conversion (`CurrencyConverter`) and locale-aware date/month/percentage formatting (`LocaleFormatters`).

## Dependencies & Boundaries

- **Plugins**: `finner.jvm.library`.
- **Module dependencies**: None (leaf module at the bottom of the dependency graph).
- **Must NOT depend on**:
  - Android SDK (`android.*`, `androidx.*`), Compose, Room (`@Entity`), Firebase, or Hilt.
  - Any other Finner module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/model/Enums.kt`
- `src/main/kotlin/com/lrds/finner/core/model/FinanceModels.kt`
- `src/main/kotlin/com/lrds/finner/core/model/MonthlySummary.kt`
- `src/main/kotlin/com/lrds/finner/core/model/SessionAndPreferencesModels.kt`
- `src/main/kotlin/com/lrds/finner/core/currency/CurrencyConverter.kt`
- `src/main/kotlin/com/lrds/finner/core/i18n/LocaleFormatters.kt`
- `src/test/kotlin/com/lrds/finner/core/model/ModelAndFormattingTest.kt`

## Patterns & Conventions

- **Exact monetary arithmetic**: Always represent money in 64-bit integer minor units (`*Cents: Long`). Never use `Float` or `Double` to store monetary balances or amounts (only exchange rates and percentages use `Double`).
- **Keep models framework-free**: Do not add `@Entity`, `@ColumnInfo`, `@StringRes`, or `@Composable` annotations here. Map string resources in `:core:ui` (`LocaleAndModelLabels.kt`) and Room persistence in `:core:database` (`Entities.kt` + `EntityMappers.kt`).
- **Pure Kotlin & `java.time`**: Models must compile and test cleanly on a standard JVM without Robolectric or Android runtime dependencies.

## Verification

```bash
./gradlew :core:model:test
```
