package app.pjb.reactum

import android.app.Application
import app.pjb.reactum.di.dbModule
import app.pjb.reactum.di.repoModule
import app.pjb.reactum.di.vmModule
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
