package app.pjb.reactum.keyboardui

import android.content.Context
import coil3.ImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.request.allowRgb565

/**
 * Shared [ImageLoader] with the GIF decoder registered, for every Reactum render surface
 * (library grid, image editor, keyboard grid/preview).
 *
 * coil-gif 3.x auto-registers its decoder through the service loader, but the factory is
 * registered explicitly here because minSdk 31 is always on the API 28+
 * [AnimatedImageDecoder] path and explicit registration does not depend on service-loader
 * behavior under R8.
 *
 * `allowRgb565` is an extension in `coil3.request` that defaults to `false` in Coil 3,
 * so `.allowRgb565(false)` below is an explicit guard, not a behavior change: when it is
 * enabled, [AnimatedImageDecoder] decodes GIF frames with `MEMORY_POLICY_LOW_RAM`
 * (5-6-5 bitmaps) instead of the default policy.
 *
 * The ordered-dither dot lattice on coarse-palette GIFs (e.g. Chang) is baked into the
 * source frames at GIF-encode time (a period-2 dither between palette colors) and shows
 * up when frames are downscaled to grid-tile size; it is not introduced by Coil decoding
 * or RGB_565, and the seed GIFs keep their originals (lattice and all). Handling the
 * lattice at render time is out of scope for this loader.
 */
object ReactumImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        instance
            ?: synchronized(this) {
                instance
                    ?: ImageLoader
                        .Builder(context.applicationContext)
                        .components { add(AnimatedImageDecoder.Factory()) }
                        .allowRgb565(false)
                        .build()
                        .also { instance = it }
            }
}
