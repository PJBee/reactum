# TODO

## Post-0.3

Deferred NICE items from the pre-release audit at `planning/2026-12-28-pre-release-audit.md` and owner reports; completed items pruned per BUILD.md "After publishing" (release history lives in GitHub Releases). Items are renumbered when the checklist is cleaned up after a release; refer to items by title in commits/docs.

1. [ ] Keyboard: user-selectable two-row (column-major) grid + size setting — post-first-release (decided 2026-12-26: one row, 144–160dp total surface; column-major keeps order→horizontal position stable across scroll)
2. [ ] F-Droid metadata and screenshots (deferred; post-0.3).
3. [ ] Replace or remove the bundled seed meme fixtures once library import/export works (e.g. a private test package); `app/src/debug/assets/seed_images/ATTRIBUTION.md` is the current stopgap. Unblocked: import/export landed (`planning/2026-12-29-plan-library-import-export.md`), so seed images can now travel as a restore fixture instead of bundled debug assets.
4. [ ] Motion pass: audit remaining instant UI actions (dialogs, chips/filter changes, settings toggles/navigation, reorder drop/settle, preview/editor transitions, etc.) and add purposeful M3 Expressive motion where missing using `MaterialTheme.motionScheme` tokens, with reduced-motion snap. (Owner directive 2026-12-30; post-0.3; not started.)
