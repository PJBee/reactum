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
                        .build()
                        .also { instance = it }
            }
}
