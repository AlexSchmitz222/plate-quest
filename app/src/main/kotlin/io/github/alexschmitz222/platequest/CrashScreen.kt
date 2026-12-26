// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import io.github.alexschmitz222.platequest.core.CrashReport
import java.text.DateFormat
import java.util.Date

/**
 * Shown instead of the app on the first start after a crash. It touches nothing of the app's data or view model, so it
 * also works when the app crashes again right at the start.
 */
@Composable
internal fun CrashScreen(report: CrashReport, onContinue: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            SymbolIcon(R.drawable.ic_bug_outline, null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.crash_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.crash_text), style = MaterialTheme.typography.bodyLarge)
            CrashCard(report)
            PillButton(stringResource(R.string.crash_continue), onContinue)
        }
    }
}

/** Settings, "Crash reports": every stored report, to see what broke. */
@Composable
internal fun CrashReportsPage(onBack: () -> Unit) {
    var reports by remember { mutableStateOf(CrashLog.files.all()) }
    Page(R.string.crash_reports, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            if (reports.isEmpty()) item { Text(stringResource(R.string.crash_none), style = MaterialTheme.typography.bodyLarge) }
            items(reports, key = { it.millis }) { CrashCard(it) }
            if (reports.isNotEmpty()) item {
                PillButton(stringResource(R.string.crash_delete), { CrashLog.files.clear(); reports = emptyList() }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
            }
        }
    }
}

/** One report: what and when, the full text on demand, and the ways to pass it on (without the messages of the errors). */
@Composable
internal fun CrashCard(report: CrashReport) {
    val context = LocalContext.current
    var open by rememberSaveable(report.millis) { mutableStateOf(false) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(report.millis))
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.softSize().padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(report.summary(), style = MaterialTheme.typography.titleMedium)
            Text(
                listOf(time, stringResource(kindLabel(report.kind)), stringResource(R.string.version, report.app)).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PillButton(stringResource(R.string.crash_report_github), { context.openLink(report.issueUrl(UpdateCheck.ISSUES_NEW)) }, kind = PillKind.Primary, icon = R.drawable.ic_open_in_new)
            PillButton(stringResource(R.string.crash_share), { share(context, report) }, icon = R.drawable.ic_share_variant_outline)
            PillButton(stringResource(R.string.crash_copy), { copy(context, report) })
            PillButton(stringResource(if (open) R.string.crash_hide else R.string.crash_show), { open = !open })
            if (open && report.forSending() != report) Text(
                stringResource(R.string.crash_messages_stay), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (open) SelectionContainer {
                Text(report.text(), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        }
    }
}

private fun kindLabel(kind: CrashReport.Kind) = when (kind) {
    CrashReport.Kind.CRASH -> R.string.crash_kind_crash
    CrashReport.Kind.NATIVE_CRASH -> R.string.crash_kind_native
    CrashReport.Kind.NOT_RESPONDING -> R.string.crash_kind_frozen
}

/** For people without a GitHub account: the report goes into any messenger. */
private fun share(context: Context, report: CrashReport) {
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report.forSending().text()) }
    context.startActivity(Intent.createChooser(send, null))
}

private fun copy(context: Context, report: CrashReport) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Plate Quest crash", report.forSending().text()))
}
