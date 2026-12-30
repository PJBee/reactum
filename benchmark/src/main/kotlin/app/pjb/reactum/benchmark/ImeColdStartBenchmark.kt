package app.pjb.reactum.benchmark

import androidx.benchmark.ExperimentalBenchmarkConfigApi
import androidx.benchmark.ExperimentalConfig
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.perfetto.ExperimentalPerfettoCaptureApi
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
 * Frame timing while the Reactum IME cold-opens: process kill → launcher activity →
 * focused search field → first keyboard frame.
 *
 * StartupTimingMetric is Activity-launch based (system_server `launching:` slices) and
 * cannot measure an IME service, so FrameTimingMetric + the perfetto trace is the
 * instrumentation (verified against benchmark 1.5.0 sources, 2026-12-29).
 *
 * Runs against the debug variant (empty library — see ImeBaselineProfileGenerator notes);
 * emulator numbers are directional/regression-only. Restores the previous default IME.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
@OptIn(ExperimentalBenchmarkConfigApi::class, ExperimentalPerfettoCaptureApi::class)
class ImeColdStartBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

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
    fun imeColdOpen() =
        benchmarkRule.measureRepeated(
            packageName = ImeBenchmarkTargets.PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            iterations = 10,
            experimentalConfig = ExperimentalConfig(),
            compilationMode = CompilationMode.None(),
            startupMode = StartupMode.COLD,
        ) {
            ImeBenchmarkTargets.summon(device)
            pressHome()
            startActivityAndWait()
            uiAutomator { onElement { isEditable }.click() }
        }
}
