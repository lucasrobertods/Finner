# `:feature:goals` — Financial Goals & Completion Forecasts

Independent feature module owning the financial objectives tab (`GoalsScreen`) and goal creation/editing sheet (`GoalDialog`).

## Responsibilities

- Render `GoalsScreen` displaying total saved progress across goals, bucket-linked goal cards, priority tags, overflow edit/delete menus, and automatic completion date forecasts calculated from monthly bucket pace.
- Provide `GoalDialog` for creating and editing goals (title, target amount, initial/extra saved amount, `EUR`/`BRL` currency, linked budget bucket with inline new-bucket creation, priority timeframe, and notes).
- Own all `goals_*`, `goal_dialog_*`, `goals_active_summary`, and `goals_forecast_estimate` string/plural resources (EN & pt-BR).

## Dependencies & Boundaries

- **Plugins**: `finner.android.feature`.
- **Module dependencies**: Strictly `:core:model`, `:core:domain`, `:core:designsystem`, `:core:ui` (via convention plugin).
- **Must NOT depend on**:
  - Other `:feature:*` modules (`:feature:dashboard`, `:feature:transactions`, `:feature:household`).
  - `:core:database`, `:core:data`, `:core:sync`, `:core:security`, Room, Firebase, or Navigation 3.

## Key Files

- `src/main/kotlin/com/lrds/finner/feature/goals/GoalsScreen.kt`
- `src/main/kotlin/com/lrds/finner/feature/goals/GoalDialog.kt`
- `src/main/res/values/strings.xml` & `src/main/res/values-pt-rBR/strings.xml`
- `src/main/res/values/plurals.xml` & `src/main/res/values-pt-rBR/plurals.xml`

## Patterns & Conventions

- **Unidirectional Data Flow**: `GoalsScreen` and `GoalDialog` receive pure `:core:model` values (`Goal`, `MonthlyDashboardData`, `CurrencyCode`, `GoalPriority`) and emit typed callbacks (`onAddGoal`, `onEditGoal`, `onDeleteGoal`, `onSaveGoal`, `onAddBucket`) wired by `:app`.
- **Navigation-agnostic scroll-to-top**: Accepts `reselectEvents: Flow<Unit> = emptyFlow()` so `:feature:goals` has zero dependency on Navigation 3.
- **Design tokens & privacy**: Consume `FinnerTheme.*` exclusively and format monetary values via `formatDisplayAmount(...)` from `:core:ui`.
- **Localization**: Use local `R` for goal resources and `com.lrds.finner.core.ui.R as CoreUiR` for shared labels (`action_*`, `bucket_*`); keep `values/` and `values-pt-rBR/` 100% aligned (including `one`/`many`/`other` plural quantities for `pt-BR`).

## Verification

```bash
./gradlew :feature:goals:compileDebugKotlin :feature:goals:lintDebug
```
