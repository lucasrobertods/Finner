# ADR 0004: Jetpack Navigation 3 Multi-Stack Routing and Feature Screen Modularization

- **Status**: Accepted
- **Date**: 2026-12-08
- **Ticket**: LUC-21

---

## Context

Finner has four primary bottom-bar destinations (**Months / Dashboard**, **Goals**, **History**, **Profile**) plus drill-down screens such as **Month Details** (`MonthDetailsScreen`) with contextual filter arguments (`year`, `month`, `initialType`, `initialBucket`).

As the UI evolved from a single-screen prototype into four independent Gradle feature modules (`:feature:dashboard`, `:feature:goals`, `:feature:transactions`, `:feature:household`), navigation needed to solve four problems cleanly:

1. **Independent per-tab back stacks & state preservation**: Switching from a drilled-down `MonthDetails` screen to `Goals` and back should preserve scroll positions, saveable Compose state, and ViewModel stores across configuration changes and process death.
2. **Type-safe route arguments**: Passing typed parameters (`year: Int`, `month: Int`, `initialType: TransactionType?`, `initialBucket: String?`) without brittle string-route interpolation or query parsing.
3. **First-class Predictive Back & directional Material 3 motion**: Supporting Android's 1:1 scrubbed predictive back gesture for detail pops and tab-to-home back gestures, plus directional shared-axis tab transitions.
4. **Decoupled feature screens**: Feature modules must remain unaware of sibling features and of the navigation library itself—rendering pure state-in / callback-out composables wired at the `:app` shell.

---

## Decision

We adopt **Jetpack Navigation 3 (`androidx.navigation3`)** in `:app` (`FinnerAppHost`, `FinnerRoutes`, `NavigationState`, `Navigator`, `FinnerTransitions`) paired with **navigation-agnostic, callback-driven feature screens** across `:feature:*`.

### 1. Type-Safe Serializable Route Keys (`FinnerRoute : NavKey`)

All routes are defined in `app/.../ui/navigation/FinnerRoutes.kt` as `@Serializable` subtypes of `sealed interface FinnerRoute : NavKey`:

- Top-level tab roots: `Dashboard`, `Goals`, `History`, `Profile`
- Detail destinations: `MonthDetails(year, month, initialType, initialBucket)`

### 2. Multi-Stack State Holder & Navigator (`NavigationState` + `Navigator`)

- `rememberNavigationState(startRoute, topLevelRoutes)` persists `topLevelRoute` via `rememberSerializable(..., NavKeySerializer())` and allocates an independent `NavBackStack<NavKey>` per top-level destination via `rememberNavBackStack(key)`.
- `NavigationState.toEntries(entryProvider)` decorates each stack with both `rememberSaveableStateHolderNavEntryDecorator()` and `rememberViewModelStoreNavEntryDecorator()`, preserving scroll state and ViewModels per tab.
- `Navigator` implements the **exit-through-home** pattern (`stacksInUse = [startRoute, topLevelRoute]`), pops to root when re-tapping an active tab with depth > 1, and emits `reselectEvents: SharedFlow<NavKey>` (consumed by screens to scroll to top) when re-tapping a root tab.

### 3. Metadata-Driven Transitions (`FinnerTransitions`)

- Each `entry<FinnerRoute.*>` attaches transition metadata (`tabMetadata(tabIndex)` or `detailMetadata()`).
- `NavDisplay` uses `forwardTransitionSpec`, `popTransitionSpec`, and `predictivePopTransitionSpec` to drive:
  - Directional Shared-Axis X + Fade-Through between bottom-bar tabs (using `targetIndex >= initialIndex`),
  - Horizontal slide + parallax + fade for `MonthDetails` push/pop, and
  - 1:1 linear-eased scrub animations for Android Predictive Back gestures.
- Navigation triggers are guarded against double-tap races via `Lifecycle.State.RESUMED` checks (`dropUnlessResumed`).

### 4. Feature Screen Modularization Boundary

- `:feature:dashboard`, `:feature:goals`, `:feature:transactions`, and `:feature:household` do **not** depend on `androidx.navigation3` or on each other.
- Each feature exposes stateless or ViewModel-backed composables accepting domain state and navigation lambdas (e.g., `onOpenDetails`, `onBack`, `reselectEvents`).
- `:app`'s `FinnerAppHost` owns the `entryProvider`, shared `FinnerFloatingScaffold`, shared `FinnerTopBar`, and cross-feature modal orchestration (`QuickTransactionModal`, `ConfirmDeleteBottomSheet`, etc.).

---

## Alternatives Considered

1. **Jetpack Navigation 2 (`navigation-compose`)**:
   - *Rejected*: Owns an opaque internal back stack that makes custom multi-stack state management, tab-reselect scroll-to-top events, and fine-grained metadata-driven predictive back animations significantly more awkward than Navigation 3's user-owned `NavBackStack`.
2. **Custom `when (currentTab)` State Switching without a Navigation Library**:
   - *Rejected*: Lacks `SaveableStateHolder` + `ViewModelStore` entry decoration, process-death serialization, and native Predictive Back gesture scrubbing out of the box.
3. **Feature-Owned `EntryProvider` Subgraphs**:
   - *Deferred*: Keeping `FinnerRoutes` and `entryProvider` centralized in `:app` is ideal for 5 routes and avoids adding Navigation 3 dependencies to every feature module. As M4 adds deeper multi-step feature flows (e.g., `:feature:assistant` or onboarding wizards), feature-contributed `@IntoSet` Hilt `EntryProviderInstaller` bindings can be introduced incrementally.

---

## Consequences

### Positive

- **Complete back-stack transparency**: `Navigator` and `NavigationState` are plain Kotlin classes that are straightforward to unit-test (`FinnerNavigationTest`) without Robolectric or instrumentation overhead.
- **Native Predictive Back**: Works seamlessly on Android 14+ with zero legacy `BackHandler` hacks.
- **Strict feature decoupling**: Feature modules remain thin, testable, and reusable with zero compile-time navigation coupling.

### Trade-offs & Risks

- **Centralized shell wiring**: `FinnerAppHost.kt` acts as the single composition root for all routes and modals; as the number of screens grows, modal state and feature ViewModels should be decomposed per feature entry so `FinnerAppHost` stays concise.
- **Early Navigation 3 ecosystem**: `androidx.navigation3` (`1.0.1`) is newer than Navigation 2; minor API idioms may evolve as adaptive multi-pane `SceneStrategy` support matures.
