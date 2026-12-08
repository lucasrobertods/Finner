# `:core:designsystem` — Tokenized Finner Design System

Pure visual design system module defining Finner's semantic color palettes (OLED dark + crisp neutral light), spacing/size/radius/shape/elevation tokens, bundled variable fonts with tabular numerals, and stateless visual primitives.

See [docs/DESIGN_SYSTEM.md](../../docs/DESIGN_SYSTEM.md) for the full token specification and M2 Konsist/Detekt enforcement rules.

## Responsibilities

- Expose all design tokens via `FinnerTheme` (`colors`, `spacing`, `sizes`, `radius`, `shapes`, `elevation`, `typography`, `numericStyles`) and `FinnerAlpha`, bridged cleanly into Material 3 `MaterialTheme`.
- Bundle Finner's variable fonts (`res/font/plus_jakarta_sans_variable.ttf`, `res/font/fraunces_variable.ttf`) with tabular lining figures (`tnum, lnum`) on every text and numeric style.
- Provide stateless, domain-agnostic UI primitives (`FinnerSectionCard`, `CircularQuickActionButton`, `FinnerFilterPill`, `finnerTopAura`, `bucketColorFor`, `bucketIconFor`) and the generic auto-compacting floating bottom navigation scaffold (`FloatingNavBarItem<T>`, `FloatingBottomNav<T>`, `FinnerFloatingScaffold<T>`, `FloatingNavBarState`).

## Dependencies & Boundaries

- **Plugins**: `finner.android.library`, `finner.android.compose`.
- **Module dependencies**: None (pure visual foundation layer).
- **Must NOT depend on**:
  - `:core:model`, `:core:domain`, `:core:data`, `:core:database`, `:core:sync`, `:core:ui`, Navigation 3, Hilt, or any `:feature:*` module.

## Key Files

- `src/main/kotlin/com/lrds/finner/core/designsystem/theme/` — `Color.kt`, `Spacing.kt`, `Size.kt`, `Shape.kt`, `Type.kt`, `Theme.kt`, `ThemePreview.kt`.
- `src/main/kotlin/com/lrds/finner/core/designsystem/component/FinnerPrimitives.kt`
- `src/main/kotlin/com/lrds/finner/core/designsystem/component/FloatingBottomNav.kt`
- `src/main/res/font/` — Bundled `plus_jakarta_sans_variable.ttf` and `fraunces_variable.ttf`.
- `src/test/kotlin/com/lrds/finner/core/designsystem/DesignSystemTokensTest.kt`
- `src/test/kotlin/com/lrds/finner/core/designsystem/FloatingNavBarStateTest.kt`

## Patterns & Conventions

- **Keep raw primitives private**: Hex color literals (`Color(0x...)`) must remain `private` inside `Color.kt`; expose only semantic roles on `FinnerColors`.
- **Mandatory tabular numerals**: Every `FinnerTypography` and `FinnerNumericStyles` definition must keep `fontFeatureSettings = "tnum, lnum"` so multi-currency numbers align cleanly.
- **No domain or navigation coupling**: Components like `FloatingBottomNav<T>` use generic keys `<T>` instead of importing Navigation 3 `NavKey` or app routes.
- **No Hilt**: Keep this module free of annotation processors so UI previews and incremental builds stay fast.

## Verification

```bash
./gradlew :core:designsystem:testDebugUnitTest :core:designsystem:lintDebug
```
