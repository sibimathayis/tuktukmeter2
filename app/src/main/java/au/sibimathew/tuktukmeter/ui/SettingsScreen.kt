package au.sibimathew.tuktukmeter.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import au.sibimathew.tuktukmeter.MeterSettings
import au.sibimathew.tuktukmeter.R
import au.sibimathew.tuktukmeter.fare.FareRegions
import au.sibimathew.tuktukmeter.fare.formatDollars
import au.sibimathew.tuktukmeter.fare.toCents
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: MeterSettings,
    onChange: (MeterSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val region = settings.region
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionTitle(stringResource(R.string.fare_area))
        FareRegions.all.forEach { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = option.id == settings.regionId,
                        onClick = { onChange(settings.copy(regionId = option.id)) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option.id == settings.regionId, onClick = null)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(option.displayName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        option.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            stringResource(R.string.more_states_soon),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SectionTitle(stringResource(R.string.update_interval_title, settings.updateIntervalSeconds))
        Slider(
            value = settings.updateIntervalSeconds.toFloat(),
            onValueChange = { onChange(settings.copy(updateIntervalSeconds = it.roundToInt())) },
            valueRange = MeterSettings.MIN_INTERVAL_SECONDS.toFloat()..MeterSettings.MAX_INTERVAL_SECONDS.toFloat(),
            steps = MeterSettings.MAX_INTERVAL_SECONDS - MeterSettings.MIN_INTERVAL_SECONDS - 1,
        )
        Text(
            stringResource(R.string.update_interval_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SectionTitle(stringResource(R.string.extras))
        ToggleRow(
            title = region.extras.passengerLevyLabel,
            subtitle = stringResource(
                R.string.levy_help,
                formatDollars(region.extras.passengerLevy.toCents()),
            ),
            checked = settings.addPassengerLevy,
            onCheckedChange = { onChange(settings.copy(addPassengerLevy = it)) },
        )
        ToggleRow(
            title = stringResource(R.string.maxi_cab),
            subtitle = stringResource(R.string.maxi_cab_help),
            checked = settings.maxiCab,
            onCheckedChange = { onChange(settings.copy(maxiCab = it)) },
        )
        ToggleRow(
            title = stringResource(R.string.non_cash_payment),
            subtitle = stringResource(R.string.non_cash_help),
            checked = settings.nonCashPayment,
            onCheckedChange = { onChange(settings.copy(nonCashPayment = it)) },
        )
        ToggleRow(
            title = stringResource(R.string.public_holiday_today),
            subtitle = stringResource(R.string.public_holiday_help),
            checked = settings.publicHolidayToday,
            onCheckedChange = { onChange(settings.copy(publicHolidayToday = it)) },
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        SectionTitle(stringResource(R.string.fare_source))
        val uriHandler = LocalUriHandler.current
        Text(
            text = region.source.title,
            style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.Underline),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clickable { uriHandler.openUri(region.source.url) },
        )
        Text(
            stringResource(R.string.fare_source_effective, region.source.effectiveFrom.toString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
