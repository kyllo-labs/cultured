# PLAN — Cultured v1 (proposed, pending operator approval)

Personal ferment/curing tracker. One user, LAN-only, phone + desktop PWA.
Dockerized day one; repo intended public (public-safe commits, scan before
push, push on word). Kotlin/Ktor + PostgreSQL + React/TS, reusing the
Kyllo Bakes service shape (pure state machine, versioned Flyway migrations,
least-privilege roles, fakes behind ports).

## 1. Domain model

- **Batch** — one thing being made: id (UUIDv7), name, type, program
  instance (copied, not referenced), startDate (America/Los_Angeles
  instant, backdatable), status `active|done|dropped`, notes.
- **ProgramTemplate** — per-type built-in seed (cider, beer, cheese, meat,
  other), user-editable. A batch **copies** the template at creation;
  later template edits never rewrite existing batches.
- **Stage** — ordered within a program: `name`; `duration` (value + unit
  h/d/wk/mo); `recurring` (optional repeating action: name + interval in
  days from stage start); `exitAction` (task at stage end: rack/transfer,
  vacuum-seal, bottle, flip-last…); `autoAdvance` (exit task completion
  moves to next stage; last stage's exit task completes the batch).
- **Task** — materialized row (so the done-log is durable): batch, stage,
  kind `recurring|exit`, `dueAt`, status `pending|done|skipped`,
  `completedAt`, optional note. Recurring: `dueAt = stageStart + k*interval`
  for k=1..n within the stage.
- **Log** — completed/skipped tasks + freeform batch notes, newest first.

Seeded templates (v1): cider (primary 14 d → *rack* → age 60 d → *bottle*),
cheese-washed (wash rind every 2 d, 30 d → dry 7 d → *vacuum*),
cheese-flip (flip every 2 d, 30 d → age 30 d → *vacuum*),
meat-cure (cure 5 d/kg weight → rinse → dry 2 wk (flip 3/7 d) → *vacuum*),
beer (primary 14 d → *bottle/keg*), kombucha/other (ferment 7 d → *bottle*).
All editable — they are starting points, not claims of brewing truth.

## 2. Semantics

- All instants UTC in the DB; user-facing dates in `America/Los_Angeles`.
- Editing a stage start re-materializes *future* tasks only; completed/skipped
  rows and their timestamps are immutable (append-only history).
- "Overdue" is derived (now > dueAt && pending), never stored.
- Batch pause: suspends task materialization; resume recomputes from resume
  time (a paused ferment is an operator admission, not a schedule time-travel).

## 3. Shape

- **Main screen (operator direction 2026-12-27):** every active ferment as a
  row; to the right a per-batch **timeline** — stage segments with the
  current position and upcoming tasks as markers, all rows sharing a common
  "today" line so due/overdue items line up vertically. Task-complete taps
  live on the row; detail view on tap.

- `service/` — Ktor + Flyway + pure scheduler/domain (ports for push);
  endpoints: batches CRUD, templates CRUD, `GET /tasks?due=`, complete/skip,
  notes. Bearer-token owner auth (single-user LAN; revisit before any
  public-network exposure).
- `web/` — React/TS PWA (Vite): due/overdue today-list first, batch detail
  timeline, program editor, install + Web Push (VAPID).
- `compose.yaml` — web + service + Postgres, healthchecks; scheduler tick
  inside the service materializes tasks and fires pushes.

## 4. Open risks (flagged, not hidden)

- Real push-service delivery **unproven** (Weekroost precedent: wiring yes,
  egress check never). M3 must prove on the actual phone or fall back to
  badge-only.
- iOS PWA push quirks + LAN HTTPS cert trust on phone — verify against docs
  at M3, not memory.
- Duration units ≠ brew-accuracy: v1 is a reminder tool; recipes are not.

## 5. UI design log (operator decisions, asked interactively)

**R1 — main screen (2026-12-27):** fixed window around today
(≈ today−7 d → +60 d), pannable/zoom; overdue loud as **dots on the bar**
(due-today bold dot; overdue red) + **red left-edge stripe** on the row;
segments **tinted by action type** (primary/aging green, drying amber,
resting grey); **tap-the-dot = done** (optional note popup), rest of row
opens detail — cheesy-hands friendly.

**R2 (2026-12-27):** creation not speed-constrained (operator: fine to mark
tasks after finishing the job) → comfortable one-screen create with inline
full-program preview; detail = **stage bar on top + vertical timeline**
below (done = check + timestamp + note; pending pinned top); main list =
**one urgency-sorted list** (overdue → due-soon → rest, type as icon chip,
no sections); paused = faded row + ⏸ badge, completed → **Archive tab**
with full history.

**R3 (2026-12-27, operator):** **mobile-first** — phone layout is the
primary design (operator: all these apps are mobile-first; desktop
squeezed = fail). Mockup: stacked rows (emoji+name / chip line, then a
**full-width 32px bar** below), 18–22px touch dots with 36px hit areas,
segment labels hidden on phone (timeline carries names), detail buttons
touch-sized.

**R4 (2026-12-27):** **Skip confirmed** as a distinct action (hollow check
in history). Bug fix from real-click test: overlapping dot hit-areas made
dense task rows un-tappable → dots collision-resolved to ≥7% spacing
(recurring tasks still listed by true date in the detail timeline).

**R6 (2026-12-27, decisions):** **Auto-capture on create** (a started
batch's schedule silently joins Templates, deduped — "everything I've
actually done"); **Template → tweak → go** start flow (inline −/+ duration
steppers; batch-local edits never touch the template); **Recipes =
structured** (named recipe: batch-size base + ingredient amounts/units +
numbered steps + paired program) with **scaling** by batch size; **third
tab** Active · Recipes · Archive with cross-links (batch detail shows its
recipe chip; recipe lists its batches). Mockup v5 implements all of it
(click-verified). Domain adds: `Recipe` (ingredients[{name,qty,unit}],
steps[], baseSize, programTemplateRef), `Batch.recipeId`, template
auto-capture on batch create.

## 7. Milestones

- **M0 scaffold** — service + web + compose boot in Docker with one
  placeholder screen and healthchecks green; toolchain pinned; no features.
- **M1 vertical slice** — create batch from template → due list → complete
  with log → autoAdvance through a canned cider program; real Postgres
  integration tests. (Core value.)
- **M2 editing** — template/program editor, backdating, pause/resume,
  skip; seeded templates; **templates auto-capture loop + Recipes tab**
  (structured, scaling, cross-links) per R6.
- **M3 PWA + push** — install, icons, Web Push with VAPID over LAN HTTPS;
  **real-phone proof gate** (or document fallback).
- **M4 public prep** — README/screenshots, license choice (open), backup
  story, full-history zero-hit scan; push only on operator word.
