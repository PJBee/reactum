package app.reactum.ui

import app.reactum.data.prefs.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext

/** Test helper: bypass first-run onboarding for screens under test. */
object SkipOnboarding {
    fun apply() = runBlocking {
        GlobalContext.get().get<SettingsRepository>().setOnboardingDone(true)
    }
}