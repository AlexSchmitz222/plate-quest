// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.alexschmitz222.platequest.core.CarObstacle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What the phone says about the message in the car at this moment. */
private data class CarState(val connected: Boolean, val obstacle: CarObstacle?, val missingPermission: String?) {
    constructor(context: Context) : this(CarVoice.projectionActive(context), CarVoice.obstacle(context), CarVoice.missingCarPermission(context))
}

/**
 * Asked again every few seconds while the page is in front, and at once when the user comes back from the system's settings.
 * Null until the first answer, which is fetched beside the main thread (Android Auto may have to start for it), and while not [active].
 */
@Composable
private fun rememberCarState(active: Boolean): CarState? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val state by produceState<CarState?>(null, owner, active) {
        if (active) owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { value = withContext(Dispatchers.IO) { CarState(context) }; delay(3000) }
        }
    }
    return state
}

/**
 * A big button that puts the Android Auto voice message on screen right now, and above it what would keep the message from
 * popping up in the car; only there while the feature is on. On the capture page ([always] false) it only shows while a car is
 * connected; in the settings it is always there, with a note when no car is connected.
 */
@Composable
internal fun CarMessage(vm: AtlasViewModel, modifier: Modifier = Modifier, always: Boolean = false) {
    val context = LocalContext.current
    val state = rememberCarState(vm.carVoice)
    // Turning it on again posts the message, and asks for the notification permission if Android took it away.
    val switch = rememberCarVoiceSwitch(vm)
    Reveal(vm.carVoice && (always || state?.connected == true), modifier) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            state?.let { CarProblems(it, detection = always) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    stringResource(R.string.car_show_now), { if (CarVoice.canNotify(context)) vm.chooseCarVoice(true) else switch(true) },
                    Modifier.weight(1f), icon = R.drawable.ic_message_text_outline,
                )
                if (state?.connected == false) InfoButton(stringResource(R.string.car_show_now), stringResource(R.string.car_show_now_hint))
            }
        }
    }
}

/** What is still missing for the message in the car, for the introduction. */
@Composable
internal fun CarSetup(vm: AtlasViewModel) {
    val state = rememberCarState(vm.carVoice)
    Reveal(vm.carVoice && state != null && (state.obstacle != null || state.missingPermission != null)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) { state?.let { CarProblems(it, detection = true) } }
    }
}

/** One row for everything that stands in the way; a tap opens the place where it is put right. */
@Composable
private fun CarProblems(state: CarState, detection: Boolean) {
    val context = LocalContext.current
    when (val obstacle = state.obstacle) {
        CarObstacle.SILENT -> ProblemRow(R.drawable.ic_bell_off_outline, R.string.car_silent, R.string.car_silent_short) { context.openScreen(CarVoice.settingsFor(context, obstacle)) }
        CarObstacle.DO_NOT_DISTURB -> ProblemRow(R.drawable.ic_bell_off_outline, R.string.car_quiet, R.string.car_quiet_short) { context.openScreen(CarVoice.settingsFor(context, obstacle)) }
        null -> Unit
    }
    val missing = state.missingPermission
    if (detection && missing != null) {
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // After two refusals Android no longer asks; then only the app's page in the system settings helps.
            val asksAgain = (context as? Activity)?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, missing) } ?: true
            if (!granted && !asksAgain) context.openScreen(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
        ProblemRow(R.drawable.ic_bluetooth, R.string.car_undetected, R.string.car_undetected_short) { permission.launch(missing) }
    }
}

/** Something that does not work yet, with a symbol in the error colour; the whole row leads to the remedy. */
@Composable
internal fun ProblemRow(@DrawableRes icon: Int, @StringRes title: Int, @StringRes remedy: Int, onClick: () -> Unit) =
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) { m ->
        ListItem(
            modifier = m,
            headlineContent = { Text(stringResource(title)) },
            supportingContent = { Text(stringResource(remedy)) },
            leadingContent = { SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.error) },
            trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
            colors = rowColors(),
        )
    }

/** What to check, step by step, when the message does not show up in the car: half of it is set in Android Auto, not here. */
@Composable
internal fun CarHelpRow() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    LinkRow(R.drawable.ic_car, R.string.car_help) { open = true }
    if (open) InfoSheet(
        stringResource(R.string.car_help), stringResource(R.string.car_help_text),
        action = { PillButton(stringResource(R.string.car_help_open), { context.openScreen(CarVoice.androidAutoSettings()) }, kind = PillKind.Primary, icon = R.drawable.ic_open_in_new) },
    ) { open = false }
}

/** The switch logic shared by the toggle and the button: turning on asks for the permissions that are missing. */
@Composable
internal fun rememberCarVoiceSwitch(vm: AtlasViewModel): (Boolean) -> Unit {
    val context = LocalContext.current
    // Without the one for Bluetooth the message still works by hand, so only the one for notifications decides.
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.chooseCarVoice(CarVoice.canNotify(context)) }
    return { on: Boolean ->
        val missing = CarVoice.missingPermissions(context)
        if (!on) vm.chooseCarVoice(false)
        else if (missing.isEmpty()) vm.chooseCarVoice(true)
        else permissions.launch(missing)
    }
}

/** Turning it on asks for the permissions first: notifications (Android 13 and newer) and nearby devices (Android 12 and newer). */
@Composable
internal fun CarVoiceToggle(vm: AtlasViewModel, compact: Boolean = false) {
    val onCarVoice = rememberCarVoiceSwitch(vm)
    SettingToggle(R.drawable.ic_message_text_outline, R.string.car_voice, vm.carVoice, onCarVoice, R.string.car_voice_short, R.string.car_voice_hint, compact = compact)
}
