package app.pjb.reactum.ui

// Shared UI constants — single source for values repeated across feature packages.

/** Adaptive grid cell minimum size for the app-local grids (skeleton + keyboard preview). */
internal const val GRID_CELL_MIN_DP = 72

/** StateFlow replay window for WhileSubscribed across ViewModels (library + settings). */
internal const val REPLAY_CACHE_MS = 5_000L
