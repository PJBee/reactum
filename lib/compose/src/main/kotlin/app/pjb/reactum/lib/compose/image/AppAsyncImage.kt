package app.pjb.reactum.lib.compose.image

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.decoder.animated.AnimatedImageDecoder
import coil3.decoder.gif.GifDecoder
import coil3.request.ImageRequest
import coil3.request.crossfade
import android.os.Build

val LocalReactumImageLoader = compositionLocalOf<ImageLoader> {
    error("No ImageLoader provided. Use LocalReactumImageLoader in a composition that provides one.")
}

@Composable
fun AppAsyncImage(
    model: Any?,
    modifier: Modifier = Modifier,
    contentDescription: String?,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val imageLoader = remember(context) {
        val loader = SingletonImageLoader.getOrDefault(context)
        if (loader != null) {
            loader
        } else {
            ImageLoader.Builder(context.applicationContext)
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

    CompositionLocalProvider(LocalReactumImageLoader provides imageLoader) {
        AsyncImage(
            model = model,
            modifier = modifier,
            contentDescription = contentDescription,
            contentScale = contentScale,
        )
    }
}
