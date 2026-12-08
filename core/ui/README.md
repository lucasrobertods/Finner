# `:core:ui` — Shared Domain-Aware UI Components & Localization

Shared Jetpack Compose UI layer bridging `:core:designsystem` and `:core:model` for chrome, privacy masking, per-app localization, model label resolution, and reusable sheets used by multiple features.

## Responsibilities

- Provide shared app chrome (`FinnerTopBar`, `YearTitleSelector`, `ExchangeRateChip`) and shared modals/overlays (`ConfirmDeleteBottomSheet`, `AppLockOverlay`).
- Provide privacy-aware balance formatting (`LocalHideBalances`, `formatDisplayAmount(...)`, `MASKED_AMOUNT_PLACEHOLDER`).
- Manage Android 13+ per-app language preferences and backwards-compatible locale wrapping (`AppLocaleManager`).
- Map pure `:core:model` enums and default bucket names to localized Android string resources (`LocaleAndModelLabels.kt`: `TransactionType.labelRes/shortLabelRes`, `EnvelopeType.labelRes`, `GoalPriority.labelRes`, `localizedBucketName`, `currentAppLocale`).
- Own shared EN / pt-BR string resources used across 2+ modules (`action_*`, `tx_type_*`, `bucket_*`, `goal_priority_*`, `year_*`, `exchange_rate_*`, `dialog_only_month`, `dialog_month_and_following`, `member_shared_fallback`, `history_row_meta`, `dashboard_approx_amount`, `month_details_entry_actions_cd`, `month_details_edit_entry`, `month_details_delete_entry`, `app_lock_*`).

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.android.compose`.
- **Module dependencies**: `api(projects.core.model)`, `api(projects.core.designsystem)`.
- **Must NOT depend on**:
  - `:core:domain`, `:core:data`, `:core:database`, `:core:sync`, `:core:security`, Hilt, Navigation 3, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/ui/FinnerTopBar.kt`
- `src/main/kotlin/com/lrds/finner/core/ui/ConfirmDeleteBottomSheet.kt`
- `src/main/kotlin/com/lrds/finner/core/ui/AppLockOverlay.kt`
- `src/main/kotlin/com/lrds/finner/core/ui/PrivacyState.kt`
- `src/main/kotlin/com/lrds/finner/core/ui/AppLocaleManager.kt`
- `src/main/kotlin/com/lrds/finner/core/ui/LocaleAndModelLabels.kt`
- `src/main/res/values/strings.xml` & `src/main/res/values-pt-rBR/strings.xml`

## Patterns & Conventions

- **Design-system tokens only**: Never introduce raw `.dp`, `.sp`, `Color(0x...)`, inline `RoundedCornerShape`, or ad-hoc `TextStyle`/`FontWeight` — consume `FinnerTheme.*` exclusively.
- **Shared string ownership**: Place a string here **only** when consumed by `:core:ui` itself or shared across multiple feature modules. Feature-specific strings belong in that feature module, and every key in `values/strings.xml` must have an exact match in `values-pt-rBR/strings.xml` with zero duplicates across modules.
- **Stateless composables**: Accept state and callbacks as parameters; never inject repositories or ViewModels here.

## Verification

```bash
./gradlew :core:ui:compileDebugKotlin :core:ui:lintDebug
```
