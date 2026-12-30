# Cultured

## Phase and context
Intake/planning only. Read docs/brief.md, docs/acceptance.md,
docs/workflow.md, and docs/handoff.md before substantial work.
These drafts do not authorize scaffolding or deployment.

## Process preference (operator, 2026-12-27)
Ask lots of design questions — especially UI — before and during each
milestone, phrased so the operator can picture the result (concrete
visual descriptions, small screenshots/mockups when available). Do not
silently decide layout, interaction, or visual language. **All apps are
mobile-first**: the phone layout is the primary design; a desktop layout
squeezed onto a phone is a fail.


## Scope
Personal ferment/curing tracker: record what has been made and what is
fermenting; each batch follows a stage program (durations, recurring
actions, exit actions) that produces due tasks — the app's core job is
"what needs doing today / overdue". Covers cider, beer, cheese, cured
meats, other ferments; bread explicitly out of scope (too fast to track).
Single user, phone + desktop, LAN-only in v1. Do not invent business
facts, quantities, or product policies. Do not choose frameworks, install
dependencies, or add modules by default. For web projects prefer
React/TypeScript; add Kotlin APIs and PostgreSQL only when approved
requirements need them. Containerization (Dockerfile + compose) is an
operator standing convention for any project with a runtime.

## Safety and working method
Use a branch/worktree per approved work item; .worktrees/ is ignored.
Raw references stay private under ignored reference/ in the canonical checkout.
Read their recorded status; preserve originals and get consent for external use.
No production credentials, customer data, real integration writes, or payments
in tests. No accounts, production, remotes, pushing, or publication without scope
approval. Preserve existing work and never inspect sibling client repositories.
Review inherited tools/configuration and memory before sensitive work.
Confirm model IDs, licenses, consent, and actual routing before configuring them.
Use frontier planning and local implementation/review only when explicitly selected.
Keep delegated agents sequential when delegation is authorized.
Approve scope, plan, and design before implementation. Research external technical
claims and version choices, and distinguish proposed from verified behavior.

## Commands
No application build/test/deployment commands have been selected or verified.
