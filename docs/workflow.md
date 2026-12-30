# Workflow (draft)

intake → approved plan → approved design → reproducible scaffold (with
Dockerfile + compose) → vertical implementation/tests → internal QA →
private review (operator on own data) → revisions → exact-candidate
sign-off → production readiness → approved launch → maintenance.

- One scoped work item per branch/worktree (`.worktrees/`); controller
  reviews diffs line-by-line and reproduces suites before merge; builders
  get bounded briefs and stop-and-report rules.
- Preview and any later production state stay separate (own database,
  secrets); tests use synthetic data only.
- Commit discipline for a public repo: assume every commit becomes public;
  no homelab paths/hostnames/personal identifiers/secrets; history scan
  gate before push; operator word required for push and for release.
- No stage, toolchain, account, cert, or deployment is implied available by
  this document — each needs actual verification at its step.
