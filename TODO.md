# TODO

- [x] Push plan commits to origin/main (local `main` is ahead of `origin/main` by the docs commits)
- [x] UI rewrite Phase 1 — Library + nav (contracts: `planning/ui-rewrite-plan.md` Task 1.1; gate: screenshots approved)
- [x] UI rewrite Phase 2 — onboarding/import/preview/tags/edit-sheet (plan Task 2.1–2.5; gate: screenshots approved)
- [x] UI rewrite Phase 3 — settings rebuilt from scratch (plan Task 3.1; gate: screenshots approved)
- [x] UI rewrite Phase 4 — keyboard grid surface + picker-ui dissolution (plan Task 4.1–4.2; gate: screenshots approved, then merge `ui-rewrite` → main)
- [x] Code review: fix duplicate import + misindented AnimatedContent lambdas in ImageEditorSheet.kt
- [x] Code review: strip debug scaffolding (createdAtMs + Log.i calls) from ReactumKeyboardService.kt
- [x] Code review: delete dead FALLBACK_PROMPT/REJECTED_MESSAGE constants in InsertionController.kt
- [x] Code review: delete never-instantiated KeyboardLibrarySource adapter in LibraryClient.kt
- [x] Code review: delete picker-ui duplicates TagChipRow.kt/SkeletonGrid.kt in app/ui/components — N/A: picker-ui was dissolved in the rewrite; the app-local copies are now the only source, nothing to dedupe
- [x] Code review: remove 5 dead string entries from app strings.xml — 4 removed; `about_title` is referenced by the rewritten SettingsScreen, so it stays
- [x] Code review: fix misplaced KDoc in ImageGrid.kt and PreviewPanel.kt — PreviewPanel fixed; ImageGrid half N/A (picker-ui dissolved, file gone)
- [x] Code review: unify test seed/navigation duplication into UiTestFixtures (RepositoryTest, DaoTest, LibraryScreenTest, etc.)
- [x] Code review: sweep fully-qualified inline references to imports across TagManagerScreen, SettingsScreenTest, ServiceSmokeTest, etc. — LibraryScreen.kt SemanticsProperties ref already gone in the rewrite (N/A); rest swept
- [x] Code review: replace magic numbers/strings with shared constants (72.dp grid cell, WhileSubscribed timeout, image/*, pendingDelete!!, getParcelableExtra)
- [x] Linter setup: ktlint + detekt wired into build (ktlint_official style, max_line_length 120, fix-all-now sweep), AFTER UI rewrite completes (decided 2026-12-21)
- [x] Unify grid columns: library screen and keyboard IME grid share one column-count setting (2/3/4/5 columns, user-selectable)
- [x] Round the corners of grid images in the library screen and keyboard IME grid (clip tiles to a shape token)