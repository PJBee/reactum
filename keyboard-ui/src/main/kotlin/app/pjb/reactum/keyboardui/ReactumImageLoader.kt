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
 * RGB_565 is disabled: `allowRgb565` is an extension in `coil3.request` and defaults to
 * `false` in Coil 3; it is kept explicit to preserve the 1a474b9 fix. When RGB_565 is
 * allowed, [AnimatedImageDecoder] decodes GIF frames into 5-6-5 bitmaps. Coarse-palette
 * GIFs (e.g. Chang: 728x728, palette steps of 36/85) pick up a visible ordered-dither dot
 * lattice when those frames are downscaled
 * to grid-tile size; at the info preview's near-1:1 scale the quantization hides in the
 * texture. Decoding at full 8-8-8 depth costs more memory per frame, but animated tiles
 * are bounded by the visible grid rows, so the quality win is worth it.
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
