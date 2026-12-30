package app.pjb.reactum.benchmark

import androidx.test.uiautomator.UiDevice

/** Shared target constants + IME summon for the Reactum IME benchmark/profile rules. */
internal object ImeBenchmarkTargets {
    /** Single-APK package: the IME service runs in the app process (one installable app). */
    const val PACKAGE = "app.pjb.reactum"

    /** IME component (keyboard/src/main/AndroidManifest.xml). */
    const val IME_COMPONENT = "app.pjb.reactum/app.pjb.reactum.keyboard.ReactumKeyboardService"

    /** Makes Reactum the default IME so focusing a text field summons it. */
    fun summon(device: UiDevice) {
        device.executeShellCommand("ime enable $IME_COMPONENT")
        device.executeShellCommand("ime set $IME_COMPONENT")
    }
}
