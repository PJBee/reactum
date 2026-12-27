package app.pjb.reactum.keyboard

import app.pjb.reactum.core.ImageMeta
import app.pjb.reactum.core.TagOrdering
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-memory grid cache (spec §8): loaded lazily on first panel show, reused on subsequent
 * shows, evicted a few seconds after hide (delayed release survives quick hide/show toggles).
 * Coil memory cache is cleared/trimmed on eviction via [onEvict].
 */
class GridCache(
    private val library: ImageLibrary,
    private val scope: CoroutineScope,
    private val onEvict: () -> Unit = {},
) {
    companion object {
        const val EVICT_DELAY_MS = 5_000L
    }

    private var cached: List<ImageMeta>? = null
    private var cachedTags: List<String> = emptyList()
    private var evictionJob: Job? = null

    /** First call loads; later calls hit the cache until eviction. */
    suspend fun show(): List<ImageMeta> {
        evictionJob?.cancel()
        evictionJob = null
        cached?.let { return it }
        val metas = library.query(tag = null)
        cached = metas
        // Smart-tag names join the chips (design decision 8): the "GIF" chip appears with
        // zero criteria logic here — the provider already attached the name to matching rows.
        // Order routes through [TagOrdering] (smart first alphabetical, then manual in the
        // GIVEN order — the provider sorts by tags.sortOrder) so the IME chip row matches
        // the library's unified listing exactly.
        cachedTags =
            TagOrdering.unified(
                smart = metas.flatMap { it.smartTags },
                manual = metas.flatMap { it.tags },
            )
        return metas
    }

    /** Schedule eviction [EVICT_DELAY_MS] after hide; a [show] before then cancels it. */
    fun hide() {
        evictionJob?.cancel()
        evictionJob =
            scope.launch {
                delay(EVICT_DELAY_MS)
                evict()
            }
    }

    private fun evict() {
        cached = null
        cachedTags = emptyList()
        onEvict()
    }

    fun tags(): List<String> = cachedTags

    fun peek(): List<ImageMeta>? = cached
}
