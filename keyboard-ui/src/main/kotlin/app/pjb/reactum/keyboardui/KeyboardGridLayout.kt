package app.pjb.reactum.keyboardui

/**
 * Layout/scroll-axis seam for the key-tap grid ([KeyboardPanel.gridLayout]). One enum, no
 * config class: changing the keyboard image grid's orientation later is a one-line caller
 * change, not a refactor of the shared panel. The default is the settled horizontal
 * sticker strip; no user-facing setting exists for this.
 */
enum class KeyboardGridLayout {
    /**
     * Single horizontally scrolling row — the flick-friendly sticker strip and the
     * shipping IME/preview default. [KeyboardPanel.gridColumns] is ignored here.
     */
    HorizontalRow,

    /** Vertical scrolling grid in fixed [KeyboardPanel.gridColumns] columns (retained alternative path). */
    VerticalGrid,
}
