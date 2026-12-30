# Handoff

> Planning/handoff packet. Read with `docs/brief.md`, `docs/acceptance.md`,
> `docs/PLAN.md` and `docs/workflow.md`. It transfers decisions and current
> state, not implementation approval.

## Current state (2026-12-30)

- **M1 (vertical slice) merged**: stage-program scheduler, batch/task API with
  bearer-token auth, and the due-list PWA. Verified end to end with a
  `docker compose` run (create → advance → done, conflict 409, auth 401) plus
  the unit/integration suite, including a regression test for bodiless `POST`
  bodies (real clients omit `Content-Length`; test clients send `0`).
- Stack: Kotlin/Ktor + PostgreSQL (`service/`), React/TypeScript PWA (`web/`),
  both containerized; `compose.yaml` brings the whole stack up locally.
- LAN-only by design for v1: single user, phone + desktop, no cloud accounts.

## Next milestones

- **M2 — program templates UI**: list/edit templates and create a batch from a
  template with a schedule preview.
- Push notifications (Web Push over LAN HTTPS with VAPID) after the template
  flow is stable, plus iOS quirks validation.

## Decisions so far

Confirmed: purpose + stage-program/due-task model; batch types (cider, beer,
cheese, meat, other; no bread); single user; phone + desktop; LAN-only v1;
PWA Web Push over LAN HTTPS (VAPID); React/TS front end, Kotlin + PostgreSQL
service; Docker from day one; repository public with public-safe commit
discipline (scan the full history before any push, push only on the owner's
word).

Semantics that are easy to get wrong and are already settled:

- A **skip** is a hollow ring (○), a **done** is a check (✓); skipping does not
  cancel a batch, it advances the stage clock.
- Tasks are **materialized** from a program's stage schedule when a batch
  starts; backdating an old batch is allowed and must recompute due dates
  deterministically.
- The service is the only writer of the schedule; the PWA is a thin, offline-
  tolerant client.

## Open questions

See `docs/brief.md` Unknowns: program templates vs fully editable schedules,
backdating rules, timezone handling, iOS push quirks, the seed type set,
hosting/backup/license choices.

## Working agreements

- Work happens in throwaway git worktrees, never in the canonical checkout; the
  controller reviews the full diff and reproduces the suites before a merge.
- Builders get bounded briefs (`docs/m*-brief.md`) and report into a bounded
  report file; no builder pushes or merges.
- Commit messages record what was verified, not just what changed.
