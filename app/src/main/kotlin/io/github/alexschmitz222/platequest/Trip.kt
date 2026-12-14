// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** The trip button on the capture page (only when trip mode is on) and the summary dialog after a trip. */
@Composable
fun TripCard(vm: AtlasViewModel) {
    if (!vm.tripMode) return
    val running = vm.tripStart != null
    ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.trip_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (running) R.string.trip_running else R.string.trip_idle),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (running) OutlinedButton({ vm.endTrip() }) { Text(stringResource(R.string.trip_end)) }
            else Button({ vm.startTrip() }) { Text(stringResource(R.string.trip_start)) }
        }
    }
    vm.tripResult?.let { s ->
        val context = LocalContext.current
        val text = "${pluralStringResource(R.plurals.trip_new_plates, s.newOrigins, s.newOrigins)}, " +
            pluralStringResource(R.plurals.trip_new_countries, s.newCountries, s.newCountries)
        AlertDialog(
            onDismissRequest = { vm.dismissTripResult() },
            title = { Text(stringResource(R.string.trip_done)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(pluralStringResource(R.plurals.trip_new_plates, s.newOrigins, s.newOrigins))
                    Text(pluralStringResource(R.plurals.trip_new_countries, s.newCountries, s.newCountries))
                    Text(pluralStringResource(R.plurals.trip_seen_again, s.seenAgain, s.seenAgain))
                }
            },
            confirmButton = { TextButton({ vm.dismissTripResult() }) { Text(stringResource(R.string.close)) } },
            dismissButton = {
                TextButton({
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "$text – ${context.getString(R.string.app_name)}") }
                    context.startActivity(Intent.createChooser(send, null))
                }) { Text(stringResource(R.string.share_progress)) }
            },
        )
    }
}
