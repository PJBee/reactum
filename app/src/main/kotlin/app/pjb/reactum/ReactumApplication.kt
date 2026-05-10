package app.pjb.reactum

import android.app.Application
import app.pjb.reactum.source.api.ImageSourceRegistry

class ReactumApplication : Application() {
    val imageSourceRegistry = ImageSourceRegistry()

    override fun onCreate() {
        super.onCreate()
        ImageSourceRegistry.set(imageSourceRegistry)
    }
}
