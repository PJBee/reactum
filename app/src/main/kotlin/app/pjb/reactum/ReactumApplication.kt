package app.pjb.reactum

import android.app.Application
import android.os.Build
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.repository.imageFileStore
import app.pjb.reactum.lib.data.repository.imageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.ImageSourceRegistry
import app.pjb.reactum.source.local.LocalLibrarySource
import coil3.SingletonImageLoader
import coil3.decoder.animated.AnimatedImageDecoder
import coil3.decoder.gif.GifDecoder

class ReactumApplication : Application(), SingletonImageLoader.Factory {

    private val _imageRepository by lazy { ImageRepository(this) }
    private val _imageFileStore by lazy { ImageFileStore(this) }
    private val _imageSourceRegistry by lazy { ImageSourceRegistry() }

    val imageRepository: ImageRepository get() = _imageRepository
    val imageFileStore: ImageFileStore get() = _imageFileStore
    val imageSourceRegistry: ImageSourceRegistry get() = _imageSourceRegistry

    override fun onCreate() {
        super.onCreate()
        ImageSourceRegistry.set(imageSourceRegistry)
        imageSourceRegistry.register(LocalLibrarySource(imageRepository, imageFileStore))
    }

    override fun newImageLoader(context: android.content.Context): coil3.ImageLoader {
        return coil3.ImageLoader.Builder(context.applicationContext)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(AnimatedImageDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}

fun android.content.Context.imageLoader(): coil3.ImageLoader = SingletonImageLoader.get(this)
