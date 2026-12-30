# M0 brief — scaffold (cultured)

> Controller brief 2026-12-27. Binding inputs: `docs/PLAN.md` (approved),
> `AGENTS.md`, `docs/brief.md`. Milestone: a scaffold that BOOTS in Docker —
> no features.

## Scope

- `service/` — Kotlin/Ktor scaffold mirroring the Kyllo Bakes order-service
  shape (gradle wrapper, JDK 25 toolchain pinned with auto-download off,
  Flyway wired with an empty `V1` baseline, pure-domain package, `/healthz`,
  bearer-token config stub). No domain features yet.
- `web/` — Vite React+TS PWA scaffold: one placeholder screen ("Cultured —
  scaffold"), manifest + service-worker registration stub, `base: "./"` not
  required (served by nginx under its own path later).
- `Dockerfile` × 2 (service: gradle build → temurin JRE alpine, non-root;
  web: node build → nginx alpine) + root `compose.yaml` (web + service +
  postgres:18 with the **`/var/lib/postgresql`** volume convention +
  healthchecks on all three) + `.dockerignore`s.

## Verification

- `./gradlew build` green; `npm run build` green in `web/`.
- This lane has NO docker daemon — do not attempt `docker compose up`; the
  controller verifies that side.
- Never print secrets/env values; never touch `DATABASE_URL` (another
  project's DB).

## Rules

- Own `service/**`, `web/**`, `compose.yaml`, `.dockerignore`s only; plus
  `.opencode/env-notes.md` (gitignored). New branch `pilot/m0-scaffold`
  from main; never push. Stop-and-report on ambiguity. Final message =
  report (files, build results, deviations).
