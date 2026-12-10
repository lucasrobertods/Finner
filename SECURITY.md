# Security Policy

## Supported Versions

Security fixes are applied to the latest state of the `main` branch.

## Reporting a Vulnerability

Please **do not** report security vulnerabilities through public GitHub issues,
pull requests, or discussions.

Instead, report vulnerabilities privately using **GitHub Private Vulnerability
Reporting**:

- Open a private advisory at
  [github.com/lucasrobertods/Finner/security/advisories/new](https://github.com/lucasrobertods/Finner/security/advisories/new)
  (or via the repository's **Security → Advisories → Report a vulnerability**
  tab).

When submitting a report, please include:

- A clear description of the vulnerability and its potential impact.
- Affected files or modules (for example, `firestore.rules`, `:core:security`,
  or `:core:sync`).
- Steps to reproduce or a minimal proof of concept.

Reports will be reviewed and acknowledged as soon as possible.

## Security Architecture Notes

- **Offline-first by default**: Local data is stored in Room with optional
  Firebase Cloud Firestore sync disabled when `app/google-services.json` is not
  present.
- **Credentials & secrets**: Firebase configuration files
  (`app/google-services.json`, `.firebaserc`) are gitignored, and staged changes
  are scanned locally with `gitleaks`.
- **On-device privacy**: Sensitive screens are protected by optional
  `BiometricPrompt` app lock (`:core:security`), balance masking, and
  `FLAG_SECURE` screenshot protection.
