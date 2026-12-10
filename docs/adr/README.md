# Architecture Decision Records (ADRs)

This directory contains Finner's **Architecture Decision Records (ADRs)**—concise, version-controlled documents capturing the *why* behind significant engineering, data-modeling, navigation, and security decisions.

## Index

| ADR | Title | Status | Date | Ticket |
| :--- | :--- | :--- | :--- | :--- |
| [0000](0000-template.md) | ADR Template (Lightweight MADR) | Reference | 2026-12-08 | LUC-21 |
| [0001](0001-multi-module-architecture-and-convention-plugins.md) | Multi-Module Gradle Architecture with Convention Plugins and Hilt DI | Accepted | 2026-12-08 | LUC-20 |
| [0002](0002-offline-first-room-firestore-sync.md) | Offline-First Architecture with Room Single Source of Truth and Optional Firestore Sync | Accepted | 2026-12-08 | LUC-21 |
| [0003](0003-minor-unit-long-monetary-arithmetic.md) | Minor-Unit `Long` Monetary Arithmetic | Accepted | 2026-12-08 | LUC-21 |
| [0004](0004-navigation-3-and-screen-modularization.md) | Jetpack Navigation 3 Multi-Stack Routing and Feature Screen Modularization | Accepted | 2026-12-08 | LUC-21 |
| [0005](0005-multi-currency-historical-fx-snapshots.md) | Multi-Currency Planning (`EUR` / `BRL`) and Per-Month Historical FX Snapshots | Accepted | 2026-12-08 | LUC-21 |
| [0006](0006-on-device-notification-parsing-privacy.md) | On-Device Bank Notification Parsing and Privacy-by-Design Guardrails | Proposed | 2026-12-08 | LUC-26 |

---

## Status Lifecycle

- **Proposed**: Architectural direction is drafted for review before implementation begins.
- **Accepted**: Decision is ratified and reflects the current architecture in `main`.
- **Deprecated**: Decision is no longer recommended for new work, though legacy code may still follow it.
- **Superseded**: Replaced by a newer ADR (link the superseding ADR in the metadata header).

## Adding a New ADR

1. Copy [`0000-template.md`](0000-template.md) to `NNNN-short-kebab-title.md` using the next sequential 4-digit number.
2. Fill in **Context**, **Decision**, **Alternatives Considered**, and **Consequences** with concrete trade-offs and references to relevant modules or classes.
3. Add a row to the **Index** table above.
4. Reference the ADR in your Pull Request description.
