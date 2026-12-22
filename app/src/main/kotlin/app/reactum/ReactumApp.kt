package app.reactum

import android.app.Application
import app.reactum.di.dbModule
import app.reactum.di.repoModule
import app.reactum.di.vmModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ReactumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ReactumApp)
            modules(dbModule, repoModule, vmModule)
        }
    }
}
