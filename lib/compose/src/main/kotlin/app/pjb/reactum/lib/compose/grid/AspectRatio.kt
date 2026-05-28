package app.pjb.reactum.lib.compose.grid

internal fun aspectRatioFor(width: Int, height: Int): Float =
    if (width > 0 && height > 0) width.toFloat() / height.toFloat() else 1f
