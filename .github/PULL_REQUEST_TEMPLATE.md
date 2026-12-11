## Summary

<!-- Briefly describe what this PR does and why -->
Implements [LUC-XXX](https://linear.app/lucas-roberto/issue/LUC-XXX):

## Changes

- <!-- Key change 1 -->
- <!-- Key change 2 -->

## Screenshots / Recordings (Light & Dark)

<!-- Attach before/after screenshots or short recordings for UI changes; mark N/A for non-UI PRs -->

| Light Mode | Dark Mode |
| :---: | :---: |
| <!-- Screenshot or N/A --> | <!-- Screenshot or N/A --> |

## Testing Performed

- [ ] `./gradlew test testDebugUnitTest` passes (JVM, Android unit tests, and Konsist architecture rules)
- [ ] `./gradlew detekt` passes
- [ ] `./gradlew lintDebug` passes
- [ ] `./gradlew assembleDebug` succeeds
- [ ] Verified on emulator / physical device (if applicable)
- [ ] Unit / UI tests added or updated for changed behavior

<!-- Notes on manual testing, edge cases verified, or emulator runs -->

## Security & Privacy Checklist

- [ ] No hardcoded secrets, API keys, tokens, or real Firebase config committed (`app/google-services.json` and `.firebaserc` remain gitignored)
- [ ] `firestore.rules` reviewed / updated if Firestore data model, queries, or sync paths changed (or N/A)
- [ ] User inputs validated and monetary arithmetic uses minor-unit `Long` values (no floating-point drift)
- [ ] Privacy guardrails respected (no PII/sensitive balances logged, `FLAG_SECURE` / balance masking preserved where applicable)

## Documentation & ADR Impact

- [ ] `README.md` / module `README.md` updated if architecture, setup, or user-facing behavior changed (or N/A)
- [ ] ADR added or updated in `docs/adr/` (see `docs/adr/README.md`) if introducing a significant architectural, data-model, or security decision (or N/A)
- [ ] Acceptance criteria from Linear issue are met and no leftover debug code remains

Closes LUC-XXX
