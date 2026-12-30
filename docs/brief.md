# Brief — Cultured (draft)

## Confirmed

- **Purpose:** personal tracker for what the operator has made and what is
  fermenting/curing. Each batch follows a **stage program** (durations,
  recurring actions, exit actions) that generates **due tasks** — the core
  job is "what needs doing today / overdue", with a done-log (when each
  flip/wash/rack actually happened).
- **Examples given:** cider — primary in one vessel for N days, then rack to
  another for final aging; cheese — wash rind every other day for ~a month,
  or flip every other day, or vacuum-seal after a while; meat — curing works
  the same way. Bread excluded (too fast to track).
- **Owner/user:** operator alone; phone + desktop; LAN-only in v1.
- **Alerting:** in-app PWA Web Push (VAPID; requires LAN HTTPS — local
  wildcard cert + LAN DNS), no external push service. Status note:
  Weekroost implements the same shape but real-push-service delivery was
  never proven there (no egress; human check pending) — cultured planning
  must treat end-to-end push as unverified until tested on the actual phone.
- **Stack preference:** React + TypeScript; Kotlin + PostgreSQL when the
  backend is approved as needed. **Dockerized from day one** (standing
  operator convention: real runtime ⇒ Dockerfile + compose).
- **Public intent:** repository intended for publication (GitHub, operator's
  account). Public-safe from commit one: no homelab paths, hostnames,
  private identifiers, or credentials anywhere in history; full-history scan
  before any push; push only on operator word.

## Unknowns (to resolve in planning)

- Program data model: built-in per-type templates, user-editable, or both.
- Batch editing semantics: backdating, re-scheduling a stage, pausing.
- Task timing: device-timezone vs server-time due computation; DST rules.
- Push delivery details (iOS PWA quirks) — verify against docs, not memory.
- v1 type coverage seed set (cider, cheese, beer, meat, other?).
- Hosting specifics on the home box, backup ownership, license choice for
  the public repo (license not yet chosen — do not assume).

No content rights or third-party data involved; data is the operator's own.
