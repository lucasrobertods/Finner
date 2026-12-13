# ADR 0006: On-Device Bank Notification Parsing and Privacy-by-Design Guardrails

- **Status**: Accepted
- **Date**: 2026-12-11
- **Ticket**: LUC-26

---

## Context

Manual transaction logging is the highest-friction habit in personal finance apps. Many users receive instant push notifications from banking and payment apps (e.g., Revolut, N26, Nubank) immediately after a card purchase or transfer.

Android provides `NotificationListenerService` (`BIND_NOTIFICATION_LISTENER_SERVICE`) to observe status-bar notifications, which enables automatic transaction suggestions without bank OAuth credentials or paid Open Banking aggregators. However, `NotificationListenerService` is a **high-privilege, high-trust permission**:

- It can technically receive notifications from every installed app—including SMS 2FA codes, private messages, emails, and health alerts.
- Mishandling notification payloads creates severe privacy risks and violates Google Play's **Permissions and APIs that Access Sensitive Information** policy if not strictly scoped, disclosed, and user-controlled.

---

## Decision

When implementing bank notification tracking (`LUC-26`), Finner will enforce a **100% on-device, opt-in, allowlist-only notification parsing architecture** with explicit user confirmation before any transaction enters the financial ledger.

```mermaid
flowchart LR
    OS["Android NotificationManager"] -->|onNotificationPosted| Gate{"1. Feature enabled?<br/>2. Package in user allowlist?"}
    Gate -->|No| Drop["Drop immediately<br/>(zero inspection, zero storage)"]
    Gate -->|Yes| Parser["On-Device BankNotificationParser<br/>(Revolut / N26 / Nubank / regex)"]
    Parser -->|ParsedTransactionCandidate| Dedupe["Deduplicate<br/>(hash: pkg + cents + merchant + window)"]
    Dedupe -->|New candidate| Room["Room: PendingTransactionSuggestionEntity<br/>(Local-only, NEVER synced to Firestore)"]
    Room -->|User reviews in Inbox / QuickTransactionModal| Confirm{"Explicit User Approval"}
    Confirm -->|Approve| Ledger["FinanceRepository.saveTransaction(...)"]
    Confirm -->|Dismiss| Discard["Delete local suggestion"]
```

### Mandatory Privacy & Security Invariants

1. **Strict Opt-In & Transparent Consent**:
   - Disabled by default. Enabling requires an explicit onboarding explainer detailing what is read, that parsing runs 100% on-device, and deep-linking to Android's system Notification Access settings.
2. **Explicit Package Allowlist (Fail-Closed)**:
   - The `NotificationListenerService` checks `sbn.packageName` against a user-controlled allowlist (e.g., Revolut, N26, Nubank) **before** accessing notification `extras` (`EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`).
   - All non-allowlisted packages (messaging, email, OTP/2FA, system apps) are discarded immediately in O(1) without reading or allocating their text payloads.
3. **100% On-Device Processing & Zero Cloud Exfiltration**:
   - Raw notification text is **never** transmitted over the network, **never** sent to Firebase/Firestore, **never** sent to analytics/Crashlytics, and **never** logged in release builds.
   - Parsed candidates are persisted **strictly locally** in a Room table (`pending_transaction_suggestions` / `PendingTransactionSuggestionEntity`, schema v8) that is excluded from `FirestoreSyncDataSource` and from Android cloud backup (`backup_rules.xml` & `data_extraction_rules.xml` exclude the `database` domain).
4. **Pluggable, Unit-Tested Parser Pipeline**:
   - Define a pure Kotlin `BankNotificationParser` interface in `:core:domain` (`com.lrds.finner.core.domain.notification`) producing `ParsedTransactionCandidate(amountCents, currency, merchant, timestampEpochMillis, sourcePackage, transactionType)`.
   - Ships with dedicated parsers (`RevolutNotificationParser`, `N26NotificationParser`, `NubankNotificationParser`) plus a conservative currency/amount regex fallback (`GenericBankNotificationParser`) orchestrated by `BankNotificationParserRegistry`, backed by deterministic unit tests covering localized formats (`€12.50`, `R$ 125,90`, refunds, declined payments, OTP/2FA alerts).
5. **Deduplication, Smart Category Inference & Human-in-the-Loop Ledger Writes**:
   - Deduplicate updated/re-posted notifications via `SuggestionDeduplicator` (deterministic SHA-256 fingerprint of `(sourcePackage, amountCents, currency, normalizedMerchant, 5-minute timeWindowBucket)` enforced with a Room `UNIQUE` index).
   - Infer the best matching category on-device via `CategoryInferenceEngine` from past local transactions and category keywords.
   - Suggestions **never** auto-insert into `transactions`. Users review via the Dashboard Pending Suggestions banner/inbox or optional local actionable notification, optionally adjust category/amount in a pre-filled `QuickTransactionModal`, and explicitly tap **Approve & Save** or **Dismiss**.
6. **Google Play Policy Readiness**:
   - Document the exact user-facing core feature justification for `BIND_NOTIFICATION_LISTENER_SERVICE`, maintain prominent in-app disclosure before permission grant, and ensure the Data Safety declaration accurately reflects that notification content is processed ephemerally on-device and never shared off-device.

---

## Alternatives Considered

1. **Open Banking / Plaid / Tink / GoCardless Aggregation**:
   - *Rejected for initial scope*: Requires recurring API/aggregator fees, region-specific PSD2/Open Finance compliance, server-side token storage, and periodic bank re-authentication—incompatible with Finner's zero-config, local-first architecture.
2. **Cloud / LLM-Based Notification Parsing**:
   - *Rejected*: Sending raw banking notification text to a remote server or third-party LLM introduces unacceptable PII exposure and violates Finner's local-first privacy posture.
3. **Auto-Inserting Parsed Transactions Directly into the Ledger**:
   - *Rejected*: False positives (declined cards, pending holds, internal transfers, promotional alerts) would silently corrupt monthly budgets and erode user trust.

---

## Consequences

### Positive

- **Minimal privacy surface**: Raw notification payloads never leave device memory; non-allowlisted apps are never even inspected.
- **Zero-cost, multi-region coverage**: Works across European and Brazilian banks without aggregator contracts or bank credentials.
- **High ledger integrity**: Deduplication + mandatory user confirmation prevent polluted budgets while reducing manual typing to one tap.

### Trade-offs & Risks

- **Parser maintenance**: Banking apps occasionally change notification wording or localization formats; mitigated by a pluggable `BankNotificationParser` interface and comprehensive regression fixtures.
- **Google Play review scrutiny**: `BIND_NOTIFICATION_LISTENER_SERVICE` requires clear Play Console justification and prominent in-app disclosure; keeping the feature strictly opt-in, allowlist-scoped, and documented here mitigates rejection risk.
- **Missed notifications**: If a user disables bank push notifications or Android OEM battery optimizers kill the listener service, transactions simply fall back to standard manual entry.
