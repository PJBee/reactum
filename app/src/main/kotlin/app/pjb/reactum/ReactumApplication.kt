// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum

import android.app.Application
import app.pjb.reactum.di.appModule
import app.pjb.reactum.source.api.ImageSourceRegistry
import app.pjb.reactum.source.local.LocalLibrarySource
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ReactumApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ReactumApplication)
            modules(appModule)
        }
        val registry: ImageSourceRegistry = get()
        val source: LocalLibrarySource = get()
        ImageSourceRegistry.set(registry)
        registry.register(source)
    }

    override fun newImageLoader(context: android.content.Context): coil3.ImageLoader {
        return coil3.ImageLoader.Builder(context.applicationContext)
            .components {
                add(AnimatedImageDecoder.Factory())
            }
            .build()
    }
}
