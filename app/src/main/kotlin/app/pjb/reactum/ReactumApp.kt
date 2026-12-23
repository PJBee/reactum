package app.pjb.reactum

import android.app.Application
import app.pjb.reactum.data.LibraryStartup
import app.pjb.reactum.di.dbModule
import app.pjb.reactum.di.repoModule
import app.pjb.reactum.di.vmModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin

class ReactumApp :
    Application(),
    KoinComponent {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ReactumApp)
            modules(dbModule, repoModule, vmModule)
        }
        val startup: LibraryStartup by inject()
        CoroutineScope(Dispatchers.IO).launch { runCatching { startup.run() } }
    }
}
