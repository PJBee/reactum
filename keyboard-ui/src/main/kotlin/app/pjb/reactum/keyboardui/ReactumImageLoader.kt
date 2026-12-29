package app.pjb.reactum.keyboardui

import android.content.Context
import coil.ImageLoader
import coil.decode.ImageDecoderDecoder

/**
 * Shared [ImageLoader] with the GIF decoder registered, for every Reactum render surface
 * (library grid, image editor, keyboard grid/preview).
 *
 * coil-gif 2.x does not auto-register decoders: the factory must be added to the component
 * registry when the loader is built (coil-gif README, tag 2.7.0). The app minSdk is 31, so
 * the API 28+ [ImageDecoderDecoder] path always applies.
 *
 * RGB_565 is disabled: Coil's default allows it, and [ImageDecoderDecoder] then decodes
 * GIF frames into 5-6-5 bitmaps. Coarse-palette GIFs (e.g. Chang: 728x728, palette steps
 * of 36/85) pick up a visible ordered-dither dot lattice when those frames are downscaled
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
                        .components { add(ImageDecoderDecoder.Factory()) }
                        .allowRgb565(false)
                        .build()
                        .also { instance = it }
            }
}
