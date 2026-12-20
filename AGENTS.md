# AGENTS.md

## Project Overview
- Reactum: Android keyboard (IME) whose keys are a scrollable grid of user-curated images; picking an image inserts it into the target app (Commit Content when the field accepts images, clipboard+prompt fallback).
- Companion app manages the library: import (photo picker / share-in), naming, flat tags, drag-reorder, search/filter; images copied into app-private storage + Room metadata DB, exposed over a signature-permission-guarded ContentProvider.
- Planned modules (single Gradle repo, not yet scaffolded): `:core` (pure JVM — ImageSource plug-in contract + models, no `android.*`), `:picker-ui` (shared tag-chips + image-grid panel), `:keyboard` (IME), `:app` (companion). Details: `planning/implementation-plan.md`.

## Superpowers skills (REQUIRED)
- Before ANY response or action — including questions — check `.omp/skills/` for a matching skill and invoke it; if it might apply (≥1% chance), you MUST use it.
- Process skills before implementation skills: `brainstorming` before creative work, `systematic-debugging` before fixes, `tdd`/`test-driven-development` when building features.
- Verify with `verification-loop` / `verification-before-completion` before claiming work complete; commit only via `git-commit`.

## Sources of truth
| Need | File |
|---|---|
| Architecture, phases, stack pins, risks | `planning/implementation-plan.md` |
| Research (IMEs, Morphe stack, licensing) | `planning/research.md` |
| Usage documentation (future; reserved) | `docs/` |
| Next steps | `TODO.md` |
| Deferred features | `IDEAS.md` |

## Tracker freshness (REQUIRED of every agent)
- Any change that alters scope MUST update the matching tracker IN THE SAME COMMIT:
  - Feature/decision deferred → add a one-line entry to `IDEAS.md` (include the key open question).
  - Idea promoted into scope → remove its `IDEAS.md` line and reflect it in `planning/implementation-plan.md`.
  - Work completes a `TODO.md` item → check it off `[x]` in the same commit (verify completion first, e.g. against git state).
  - Completed item discovered after the fact → check it off with a docs commit; never leave `[ ]` on done work.
- `TODO.md` = ad-hoc next steps only; roadmap items live in the plan's phases — do not duplicate plan phases into TODO.md.
- `IDEAS.md` = deferred backlog; do not duplicate settled plan content; prune entries that become obsolete.
- When scaffolding begins (plan Phase 1), add real build/test commands to AGENTS.md and remove the "no build system" note.

## Commits
- Always use Conventional Commits (`feat:`, `fix:`, `chore:`, ...).
- Always commit via the `git-commit` skill; never hand-write commit messages or run `git commit` directly.

## Kotlin/Android work
- Before Kotlin/Android tasks, read the relevant project skills in `.omp/skills/`: kotlin-patterns, kotlin-testing, kotlin-coroutines-flows, hexagonal-architecture, android-clean-architecture, coding-standards.
- No build system exists yet — commands come from `planning/implementation-plan.md` §12-§13 once Phase 1 lands; never invent commands.