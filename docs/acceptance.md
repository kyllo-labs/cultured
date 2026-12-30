# Acceptance criteria (draft — nothing passes by writing this)

- [ ] Intake approved: scope, types, exclusions (bread), single-user model.
- [ ] Behavior: create batch (type, name, start date, notes) from a stage
      program; adjust durations/dates; due + overdue task list; recurring
      actions (e.g. every 2 days) generate tasks per stage; exit actions
      (rack/transfer, vacuum-seal, bottle) appear as tasks; marking done
      records a timestamped log entry; stage advance follows the program.
- [ ] Programs editable per batch instance without corrupting history.
- [ ] PWA installs on phone + desktop; Web Push delivers due-task alerts
      over LAN HTTPS; in-app list still authoritative when offline.
- [ ] Reproducible container build: `docker compose up` runs app + database
      from a clean checkout; verified over HTTP, healthchecks green.
- [ ] Tests: pure state/schedule logic unit-tested; integration tests on real
      Postgres; no production data or credentials in fixtures.
- [ ] Public-safe: full-history scan ZERO HITS before any push; no remote or
      push without operator word.
- [ ] Backup/restore story for user data; release approval separate from
      implementation approval.
