# Branch Protection Guidelines (`main`)

This document defines the recommended GitHub branch protection ruleset for `main` to ensure every change merged into Finner passes automated build, test, static analysis, and security checks.

## Recommended GitHub Ruleset for `main`

Configure under **Repository Settings → Rules → Rulesets → New branch ruleset** (target branch: `main`, enforcement status: **Active**):

### 1. Pull Request & History Controls

- **Require a pull request before merging**: Enabled
  - **Require approvals**: `1` when collaborating with reviewers (can be `0` for solo maintenance while keeping PR workflow mandatory)
  - **Dismiss stale pull request approvals when new commits are pushed**: Enabled
  - **Require conversation resolution before merging**: Enabled
- **Require linear history**: Enabled (use **Squash and merge** or **Rebase and merge**)
- **Block force pushes**: Enabled
- **Restrict deletions**: Enabled

### 2. Required Status Checks

Enable **Require status checks to pass** and **Require branches to be up to date before merging**, then select the following CI checks:

| Check Name | Workflow | What It Enforces |
| :--- | :--- | :--- |
| `Gitleaks Secret Scan` | `.github/workflows/ci.yml` | Server-side secret scanning across commit history and PR diffs (complements the local pre-commit hook) |
| `Build & Unit Tests (JVM, Android & Konsist)` | `.github/workflows/ci.yml` | `./gradlew test testDebugUnitTest` (JVM, Android, and Konsist architecture rules) and `./gradlew assembleDebug` using the safe CI `google-services.json.example` fixture |
| `Static Analysis (Detekt & Android Lint)` | `.github/workflows/ci.yml` | `./gradlew detekt` (Kotlin + Compose rules) and `./gradlew lintDebug` (i18n, security, and accessibility lint gates) |
| `Semgrep SAST (Kotlin / Android / OWASP)` | `.github/workflows/semgrep.yml` | Static security analysis against `p/kotlin`, `r/java.android`, and `p/owasp-top-ten` |

> [!NOTE]
> As additional M2 quality gates are added (such as Kover test coverage verification and Compose screenshot tests), add their status checks to this required list.

### 3. Pull Request Hygiene

Every pull request targeting `main` automatically loads [`.github/PULL_REQUEST_TEMPLATE.md`](../.github/PULL_REQUEST_TEMPLATE.md). Authors should ensure:

- A Linear issue link and closing keyword (`Closes LUC-XXX`) are included.
- Light and Dark mode screenshots or recordings are attached for UI changes.
- The Security & Privacy checklist (`firestore.rules`, no hardcoded secrets, input validation, `FLAG_SECURE`/masking) is completed.
- `README.md` and `docs/adr/` impacts are evaluated and updated when applicable.

## Applying via GitHub CLI (`gh`)

If you have repository admin permissions, you can apply the classic branch protection rule for `main` directly with `gh api`:

```bash
gh api \
  --method PUT \
  -H "Accept: application/vnd.github+json" \
  /repos/lucasrobertods/Finner/branches/main/protection \
  --input - <<'EOF'
{
  "required_status_checks": {
    "strict": true,
    "contexts": [
      "Gitleaks Secret Scan",
      "Build & Unit Tests (JVM, Android & Konsist)",
      "Static Analysis (Detekt & Android Lint)",
      "Semgrep SAST (Kotlin / Android / OWASP)"
    ]
  },
  "enforce_admins": false,
  "required_pull_request_reviews": {
    "dismiss_stale_reviews": true,
    "required_approving_review_count": 0
  },
  "restrictions": null,
  "required_linear_history": true,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_conversation_resolution": true
}
EOF
```

> [!TIP]
> Set `"enforce_admins": true` and `"required_approving_review_count": 1` once additional contributors join the repository.
