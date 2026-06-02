// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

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
import coil3.request.ImageRequest
import coil3.request.crossfade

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
        SingletonImageLoader.get(context)
    }

    val requestModel = when (model) {
        is String -> ImageRequest.Builder(context)
            .data(model)
            .crossfade(300)
            .build()
        else -> model
    }

    CompositionLocalProvider(LocalReactumImageLoader provides imageLoader) {
        AsyncImage(
            model = requestModel,
            modifier = modifier,
            contentDescription = contentDescription,
            contentScale = contentScale,
        )
    }
}
