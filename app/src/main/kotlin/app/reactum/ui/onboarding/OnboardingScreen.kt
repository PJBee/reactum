package app.reactum.ui.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.reactum.R

/** Test hook: forces the IME-enabled state so tests are deterministic (mirrors SettingsScreenHooks). */
object OnboardingScreenHooks {
    // Snapshot state: tests flip it after first composition and expect recomposition.
    var imeEnabledOverride by mutableStateOf<Boolean?>(null)
}

/**
 * First-run onboarding (spec §10): enable-keyboard CTA + import CTA, shown once.
 * Dismissal ("Get started") is the caller's job — it persists the flag.
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val imeEnabled = OnboardingScreenHooks.imeEnabledOverride ?: context.isReactumImeEnabled()
    Scaffold(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.onboarding_supporting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            // Already-enabled IMEs get the M3 disabled state instead of a dead CTA.
            Button(
                enabled = !imeEnabled,
                onClick = { context.startActivity(keyboardSettingsIntent()) },
            ) {
                Text(stringResource(R.string.onboarding_enable))
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = {
                context.startActivity(importImagesIntent())
                onFinished()
            }) {
                Text(stringResource(R.string.import_images))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(
                    if (imeEnabled) R.string.onboarding_enabled
                    else R.string.onboarding_disabled,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onFinished) {
                Text(stringResource(R.string.get_started))
            }
        }
    }
}

/** Whether Reactum is among the enabled input methods (critique F10). */
internal fun android.content.Context.isReactumImeEnabled(): Boolean {
    val imm = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
        ?: return false
    // Settings.Secure enabled_input_methods is unreadable at targetSdk 34+;
    // the enabled IME list is the public equivalent. Best-effort: some emulators
    // return stale lists, so a miss keeps the CTA active (safe default).
    return runCatching {
        imm.enabledInputMethodList.any { it.packageName == "app.reactum.keyboard" }
    }.getOrDefault(false)
}

internal fun keyboardSettingsIntent(): Intent =
    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Import CTA lands in the companion app, where the import pipeline lives. */
internal fun importImagesIntent(): Intent =
    Intent().setClassName("app.reactum", "app.reactum.MainActivity")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)