// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Attempt
import io.github.alexschmitz222.platequest.core.Elsewhere
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.Resolution

/**
 * "Voice input" on a page of its own: what can be said, a field to try a sentence (typed or spoken) that shows
 * step by step how it is read, and the last sentences that were heard, in the app, in the car or by an assistant.
 */
@Composable
fun VoiceCheck(vm: AtlasViewModel, onBack: () -> Unit) {
    // The car, an assistant and the connection receiver write to the log while the app is open.
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.refreshVoiceLog() }
    Page(R.string.voice_help_title, onBack) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    listOf(R.string.voice_help_1, R.string.voice_help_2, R.string.voice_help_3, R.string.voice_help_4, R.string.voice_help_5, R.string.voice_help_7, R.string.voice_help_6)
                        .forEach { Text("•  " + stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                }
            }

            Heading(R.string.voice_try_title)
            Tryout(vm)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.voice_log_title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                if (vm.voiceLog.isNotEmpty()) PillButton(stringResource(R.string.voice_log_clear), { vm.clearVoiceLog() }, Modifier)
            }
            if (vm.voiceLog.isEmpty()) Text(stringResource(R.string.voice_log_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
            vm.voiceLog.forEach { entry ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                        Text(io.github.alexschmitz222.platequest.core.Dates.dateTime(entry.millis, locale) + " · " + sourceLabel(entry.source), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        entry.heard.forEachIndexed { i, h -> Text("${if (i == 0) "“" else "   “"}$h”", style = MaterialTheme.typography.bodyMedium) }
                        Text("→ " + resultLabel(entry.result), style = MaterialTheme.typography.titleSmall, color = if (entry.result == VoiceLogEntry.NOT_FOUND) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(res: Int) = Text(stringResource(res), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })

@Composable
private fun sourceLabel(source: String) = stringResource(when (source) {
    "voice" -> R.string.voice_source_voice
    "car" -> R.string.voice_source_car
    "assistant" -> R.string.voice_source_assistant
    "connection" -> R.string.voice_source_connection
    else -> R.string.voice_source_typed
})

/** A stored result in the app language; what is no fixed phrase (codes and places) stays as it is. */
@Composable
private fun resultLabel(result: String): String = when {
    result == VoiceLogEntry.NOT_FOUND -> stringResource(R.string.voice_none)
    result.endsWith(VoiceLogEntry.GUIDE) -> stringResource(R.string.voice_log_guide, result.removeSuffix(VoiceLogEntry.GUIDE))
    result.endsWith(VoiceLogEntry.WHOLE_COUNTRY) -> stringResource(R.string.voice_log_whole, result.removeSuffix(VoiceLogEntry.WHOLE_COUNTRY))
    else -> CarEvent.entries.firstOrNull { it.stored == result }?.let { stringResource(it.label) } ?: result
}

/** A field that reads a sentence without storing a find, and the steps of the reading. */
@Composable
private fun Tryout(vm: AtlasViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    var heard by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val context = LocalContext.current
    val speakPrompt = stringResource(R.string.speak_prompt)
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrEmpty()) { heard = spoken; text = spoken.first() }
    }
    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
    }
    val canSpeak = remember { intent.resolveActivity(context.packageManager) != null }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        OutlinedTextField(
            text, { text = it; heard = listOf(it) }, Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.voice_try_hint)) },
            trailingIcon = if (canSpeak) {
                { IconButton({ intent.putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt); speech.launchSafely(context, intent) }) { SymbolIcon(R.drawable.ic_microphone, stringResource(R.string.speak)) } }
            } else null,
            singleLine = true, shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = {}),
        )
        val sentences = heard.filter { it.isNotBlank() }
        if (sentences.isNotEmpty()) Reading(vm.resolveSpoken(sentences), vm)
    }
}

@Composable
private fun Reading(resolution: Resolution, vm: AtlasViewModel) {
    val chosen = resolution.chosen
    val elsewhere = vm.elsewhere(resolution)
    val isTaken = elsewhere is Elsewhere.Known && elsewhere.result is ParseResult.Match || elsewhere is Elsewhere.Written && elsewhere.wholeCountry != null
    val ok = resolution.question != null || resolution.match != null || chosen?.wholeCountry == true || isTaken
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (ok) MaterialTheme.colorScheme.primaryContainer else if (resolution.ambiguous != null || elsewhere != null) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            Text(resultLabel(VoiceLogEntry.describe(resolution, elsewhere)), style = MaterialTheme.typography.titleMedium)
            if (resolution.attempts.isNotEmpty()) Text(stringResource(R.string.voice_attempts), style = MaterialTheme.typography.labelMedium)
            resolution.attempts.forEach { AttemptRow(it, vm, picked = it === chosen) }
        }
    }
}

@Composable
private fun AttemptRow(a: Attempt, vm: AtlasViewModel, picked: Boolean) {
    val country = vm.countries.firstOrNull { it.code == a.countryCode }?.name ?: a.countryCode
    val result = when {
        a.wholeCountry -> stringResource(R.string.voice_whole_country)
        else -> when (val r = a.result) {
            is ParseResult.Match -> "${r.region.code} ${r.region.name}"
            is ParseResult.Ambiguous -> "? " + r.candidates.take(4).joinToString(", ") { it.code }
            else -> stringResource(R.string.voice_none)
        }
    }
    Text(
        (if (picked) "✔ " else "· ") + "“${a.reading.text}” · $country → $result",
        style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
    )
}
