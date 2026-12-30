package app.pjb.reactum.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.uiAutomator
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Baseline profile for Reactum's critical user journey: cold IME open — service creation,
 * onCreateInputView, first keyboard grid/chrome frame.
 *
 * Library state: the profiled variant is the release build, and DebugSeeder is debug-only,
 * so the library is EMPTY — the profiled path is the empty-state grid. Image decoding is
 * async (Coil) and lands after the first frame; it is excluded from this profile.
 *
 * Restores the previous default IME afterwards (the rule sets Reactum as default).
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ImeBaselineProfileGenerator {
    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private var previousIme: String? = null

    @Before
    fun rememberDefaultIme() {
        previousIme = device.executeShellCommand("settings get secure default_input_method").trim()
    }

    @After
    fun restoreDefaultIme() {
        previousIme?.let { device.executeShellCommand("ime set $it") }
    }

    @Test
    fun imeOpen() =
        baselineProfileRule.collect(
            packageName = ImeBenchmarkTargets.PACKAGE,
            // Also emits startup-profile rules so R8/D8 can lay out the IME cold-start
            // path in the primary dex.
            includeInStartupProfile = true,
            profileBlock = {
                ImeBenchmarkTargets.summon(device)
                startActivityAndWait()
                // Focus the library search field → the system shows the default (Reactum) IME.
                uiAutomator { onElement { isEditable }.click() }
            },
        )
}
