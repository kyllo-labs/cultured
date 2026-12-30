# M1 report — vertical slice (pilot/m1-slice)

Resumed from the dead builder session: worktree existed at
`.worktrees/m1` on `pilot/m1-slice` at M0 tip with zero code written;
everything below is new. No merge, no push, no docker/compose runs.

## Files

Service (new):
- `service/src/main/resources/db/migration/V2__m1_schema.sql` — program_template,
  stage, batch, batch_stage, task per brief (timestamptz UTC, status CHECKs).
- `V3__seed_cider.sql` — ONE template: primary 14 d → Rack to secondary →
  age 60 d → Bottle (autoAdvance both; last exit completes batch).
- `domain/Scheduler.kt` — pure scheduler: ProgramSpec/materialize(), recurring
  due = stageStart + k×interval while within stage, exit due = stage end,
  calendar-month support, all UTC, no I/O.
- `repo/Repository.kt` — plain JDBC (no new deps), row mappers.
- `service/BatchService.kt` — create/complete/skip; exit → advance stage;
  final exit → batch done; skip never advances.
- `api/Routes.kt`, `api/Json.kt`, `api/Maps.kt`, `api/Settle.kt` — endpoints:
  POST/GET /batches, GET /batches/{id}, GET /tasks (status/due filters,
  derived overdue), POST /tasks/{id}/complete|{skip} (409 on non-pending),
  GET /templates (for the form).
- `Application.kt` — bearer-token middleware (`CULTURED_TOKEN`, /healthz
  exempt), DB wiring, StatusPages mapping Conflict→409 / NotFound→404.

Service (modified): `build.gradle.kts` (test env scrub + CULTURED_TEST_DB
passthrough; ktor-client-content-negotiation test dep), `SmokeTest.kt`
(adjusted for scrubbed DATABASE_URL).

Tests: `SchedulerTest.kt` (7 unit), `IntegrationTest.kt` (5 JUnit cases that
fork one child JVM per scenario — module() reads real env by design),
`IntegrationRunner.kt` (child scenarios on REAL Postgres).

Web: `src/App.tsx` (due/overdue list, overdue-first + red stripe, tiny
new-batch form, token setting; mobile-first dark), `src/index.css`,
`nginx.conf` (added `/api/` → `http://service:8080/` proxy — M0 had none;
brief said "existing nginx proxy", it didn't exist, so I added it).

## Verify battery

Throwaway Postgres in-lane: mise postgres 18.7, initdb under
/tmp/opencode/m1/pgdata, port 55432, db `cultured_test` (never any
environment DATABASE_URL; gradle test task scrubs DATABASE_URL).

1. `CULTURED_TEST_DB=… ./gradlew test --rerun` → BUILD SUCCESSFUL
   - SchedulerTest 7/7, SmokeTest 1/1
   - IntegrationTest 5/5 scenarios, 24 assertions total, 0 failures
     (create→materialize order; complete→advance→final done; double-complete
     409 + skip + 404; overdue filter + 401 + healthz exempt; bad template 404)
2. Plain `./gradlew test` (no env) → green, integration skipped (0.04 s).
3. `npm run build` (web/) → green, PWA precache 9 entries.

## Controller-pending

- `docker compose up` verification (no daemon in this lane).
- Deviation to note: web now calls `/api/*`; compose/nginx must keep the
  proxy (added in web/nginx.conf).

## Approval-prompting commands used

- `mise install -y postgres@18.7` (toolchain download into lane mise dir)
- `initdb`/`pg_ctl start`/`createdb` under /tmp/opencode/m1 (throwaway DB)

## Controller review (2026-12-28/29) — compose E2E green after 1 fix

- **Bug found in live compose E2E (fixed by controller):** bodiless POST
  (`complete`/`skip`, exactly as the PWA sends it) returned 500 —
  `receiveNullable` only guarded `Content-Length: 0`; curl/browsers omit the
  header entirely. Fixed in `api/Json.kt`; regression scenario `emptybody`
  added (in-memory test client omits CL like curl; the real engine sends
  "0", which is why the original suite missed it).
- **Verified controller-side:** compose up green; E2E over HTTP: create →
  materialize order → bodiless complete 200 → double/skip 409 → stage
  advance → final exit → batch done → 401 no-token.
- **M2 notes (non-blocking):** bad UUID / bad startAt in body → 500 instead
  of 400/404 (`/batches/{id}`, POST /batches); `settle()` multi-write not
  transactional (crash mid-advance could leave stage state split).
