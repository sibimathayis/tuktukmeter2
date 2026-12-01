package au.sibimathew.tuktukmeter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import au.sibimathew.tuktukmeter.MeterSettings
import au.sibimathew.tuktukmeter.MeterState
import au.sibimathew.tuktukmeter.R
import au.sibimathew.tuktukmeter.fare.AppliedTariff
import au.sibimathew.tuktukmeter.fare.FareBreakdown
import au.sibimathew.tuktukmeter.fare.FareRegion
import au.sibimathew.tuktukmeter.fare.formatDollars
import au.sibimathew.tuktukmeter.meter.MeterReading
import au.sibimathew.tuktukmeter.ui.theme.TukTukMeterTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MeterScreen(
    state: MeterState,
    settings: MeterSettings,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onNewTrip: () -> Unit,
    onAddToll: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (state) {
            MeterState.Idle -> IdleContent(settings, onStart)
            is MeterState.AcquiringGps -> AcquiringContent(state, onStop)
            is MeterState.Running -> RunningContent(state.region, state.tariff, state.reading, onStop, onAddToll)
            is MeterState.Finished -> FinishedContent(state, onNewTrip)
        }
    }
}

@Composable
private fun IdleContent(settings: MeterSettings, onStart: () -> Unit) {
    val region = settings.region
    FareDisplay(cents = 0, caption = stringResource(R.string.estimated_fare))
    Text(
        text = stringResource(R.string.region_line, region.displayName, region.description),
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        text = stringResource(R.string.interval_line, settings.updateIntervalSeconds),
        style = MaterialTheme.typography.bodyMedium,
    )
    Button(
        onClick = onStart,
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
    ) {
        Text(stringResource(R.string.start_meter), fontSize = 22.sp)
    }
    Disclaimer(region)
}

@Composable
private fun AcquiringContent(state: MeterState.AcquiringGps, onCancel: () -> Unit) {
    FareDisplay(cents = 0, caption = stringResource(R.string.estimated_fare))
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.padding(end = 16.dp))
        Text(
            text = stringResource(
                if (state.gpsDisabled) R.string.gps_disabled else R.string.acquiring_gps
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.cancel))
    }
}

@Composable
private fun RunningContent(
    region: FareRegion,
    tariff: AppliedTariff,
    reading: MeterReading,
    onStop: () -> Unit,
    onAddToll: (Double) -> Unit,
) {
    var showTollDialog by remember { mutableStateOf(false) }

    FareDisplay(cents = reading.fare.totalCents, caption = stringResource(R.string.estimated_fare))
    TariffLine(region, tariff)
    TripStats(reading)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { showTollDialog = true }, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.add_toll))
        }
        Button(
            onClick = onStop,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
            Text(stringResource(R.string.stop_meter))
        }
    }
    Breakdown(region, reading.fare)

    if (showTollDialog) {
        TollDialog(
            onDismiss = { showTollDialog = false },
            onConfirm = {
                onAddToll(it)
                showTollDialog = false
            },
        )
    }
}

@Composable
private fun FinishedContent(state: MeterState.Finished, onNewTrip: () -> Unit) {
    FareDisplay(cents = state.reading.fare.totalCents, caption = stringResource(R.string.final_estimate))
    Text(
        text = stringResource(
            R.string.trip_started_at,
            state.startedAt.format(DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())),
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
    TariffLine(state.region, state.tariff)
    TripStats(state.reading)
    Breakdown(state.region, state.reading.fare)
    Button(onClick = onNewTrip, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.new_trip))
    }
    Disclaimer(state.region)
}

@Composable
private fun FareDisplay(cents: Long, caption: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(caption, style = MaterialTheme.typography.titleMedium)
            Text(
                text = formatDollars(cents),
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TariffLine(region: FareRegion, tariff: AppliedTariff) {
    val peak = if (tariff.isPeak) " + " + stringResource(R.string.peak_hire) else ""
    Text(
        text = region.displayName + " · " + tariff.rateKind.label + peak,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun TripStats(reading: MeterReading) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Stat(
            label = stringResource(R.string.distance),
            value = String.format(Locale.getDefault(), "%.2f km", reading.totalDistanceM / 1000.0),
            modifier = Modifier.weight(1f),
        )
        Stat(
            label = stringResource(R.string.speed),
            value = String.format(Locale.getDefault(), "%.0f km/h", reading.currentSpeedKmh),
            modifier = Modifier.weight(1f),
        )
        Stat(
            label = stringResource(R.string.time),
            value = formatDuration(reading.elapsedMillis),
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        text = stringResource(
            if (reading.isWaiting) R.string.charging_waiting else R.string.charging_distance
        ) + " · " + stringResource(R.string.waiting_total, formatDuration(reading.waitingMillis)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Breakdown(region: FareRegion, fare: FareBreakdown) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.breakdown), style = MaterialTheme.typography.titleSmall)
            BreakdownRow(stringResource(R.string.hiring_charge), fare.hiringCents)
            BreakdownRow(stringResource(R.string.peak_hire), fare.peakHiringCents)
            BreakdownRow(stringResource(R.string.distance_charge), fare.distanceCents)
            BreakdownRow(stringResource(R.string.waiting_charge), fare.waitingCents)
            BreakdownRow(stringResource(R.string.maxi_cab_loading), fare.maxiCabCents)
            BreakdownRow(region.extras.passengerLevyLabel, fare.levyCents)
            BreakdownRow(stringResource(R.string.tolls), fare.tollsCents)
            BreakdownRow(stringResource(R.string.non_cash_surcharge), fare.nonCashSurchargeCents)
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            BreakdownRow(stringResource(R.string.total), fare.totalCents, alwaysShow = true, bold = true)
        }
    }
}

@Composable
private fun BreakdownRow(label: String, cents: Long, alwaysShow: Boolean = false, bold: Boolean = false) {
    if (cents == 0L && !alwaysShow) return
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = weight)
        Text(formatDollars(cents), fontWeight = weight, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun TollDialog(onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf("") }
    val amount = text.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_toll)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.toll_amount)) },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { amount?.let(onConfirm) },
                enabled = amount != null && amount > 0,
            ) { Text(stringResource(R.string.add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun Disclaimer(region: FareRegion) {
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.disclaimer, region.source.title, region.source.effectiveFrom.toString()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

@Preview(showBackground = true)
@Composable
private fun IdlePreview() {
    TukTukMeterTheme {
        MeterScreen(MeterState.Idle, MeterSettings(), {}, {}, {}, {})
    }
}
