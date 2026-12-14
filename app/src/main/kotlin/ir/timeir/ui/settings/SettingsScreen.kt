package ir.timeir.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.BuildConfig
import ir.timeir.R
import ir.timeir.data.SoundChoice
import ir.timeir.di.appViewModel
import ir.timeir.domain.prayer.AsrJuristic
import ir.timeir.domain.prayer.PrayerCalculationMethod
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    onCityClick: () -> Unit,
    viewModel: SettingsViewModel = appViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    var editingPrayer by remember { mutableStateOf<PrayerType?>(null) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item { SectionHeader(stringResource(R.string.settings_appearance)) }
        item { ThemeSelector(settings.themeMode, viewModel::setTheme) }

        item { SectionHeader(stringResource(R.string.settings_notifications)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_date_notification),
                description = stringResource(R.string.settings_date_notification_desc),
            ) {
                Switch(
                    checked = settings.dateNotificationEnabled,
                    onCheckedChange = viewModel::setDateNotification,
                )
            }
        }

        item { SectionHeader(stringResource(R.string.settings_azan)) }
        item {
            SettingRow(title = stringResource(R.string.settings_city)) {
                Text(
                    text = viewModel.cities.firstOrNull { it.id == settings.cityId }?.name ?: settings.cityId,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onCityClick),
                )
            }
        }
        item {
            OptionRow(
                title = stringResource(R.string.settings_calculation_method),
                current = settings.calculationMethod.persianName,
                options = PrayerCalculationMethod.entries.map { it.persianName },
                onSelect = { viewModel.setCalculationMethod(PrayerCalculationMethod.entries[it]) },
            )
        }
        item {
            OptionRow(
                title = stringResource(R.string.settings_asr_juristic),
                current = if (settings.asrJuristic == AsrJuristic.SHAFI)
                    stringResource(R.string.settings_asr_shafi) else stringResource(R.string.settings_asr_hanafi),
                options = listOf(stringResource(R.string.settings_asr_shafi), stringResource(R.string.settings_asr_hanafi)),
                onSelect = { viewModel.setAsrJuristic(if (it == 0) AsrJuristic.SHAFI else AsrJuristic.HANAFI) },
            )
        }
        item {
            SettingRow(
                title = stringResource(R.string.settings_week_start),
                description = stringResource(R.string.settings_week_start_desc),
            ) {}
        }
        item {
            Text(
                text = stringResource(R.string.settings_prayers),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        val azanPrayers = PrayerType.AZAN_TYPES.sortedBy { it.ordinal }
        items(count = azanPrayers.size) { index ->
            val type = azanPrayers[index]
            PrayerSettingRow(
                type = type,
                enabled = settings.prayerSettings.isEnabled(type),
                onToggle = { viewModel.setPrayerEnabled(type, it) },
                onClick = { editingPrayer = type },
            )
        }

        item { SectionHeader(stringResource(R.string.settings_battery_optimization)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_battery_optimization),
                description = stringResource(R.string.settings_battery_optimization_desc),
            ) {
                TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }) { Text(stringResource(R.string.settings_battery_exempt)) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
            val exactAllowed = alarmManager?.canScheduleExactAlarms() == true
            item {
                SettingRow(
                    title = stringResource(R.string.settings_exact_alarm),
                    description = if (exactAllowed) {
                        stringResource(R.string.settings_exact_alarm_granted)
                    } else {
                        stringResource(R.string.settings_exact_alarm_desc)
                    },
                ) {
                    if (!exactAllowed) {
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        }) { Text(stringResource(R.string.onboarding_allow)) }
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_about)) }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.about_data_source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    editingPrayer?.let { type ->
        PrayerSettingsDialog(
            type = type,
            enabled = settings.prayerSettings.isEnabled(type),
            sound = settings.prayerSettings.soundFor(type),
            offset = settings.prayerSettings.offsetFor(type),
            volume = settings.prayerSettings.volumeFor(type),
            onEnabled = { viewModel.setPrayerEnabled(type, it) },
            onSound = { viewModel.setPrayerSound(type, it) },
            onOffset = { viewModel.setPrayerOffset(type, it) },
            onVolume = { viewModel.setPrayerVolume(type, it) },
            onDismiss = { editingPrayer = null },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ThemeSelector(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(modifier = Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = current == ThemeMode.SYSTEM, onClick = { onSelect(ThemeMode.SYSTEM) }, label = { Text(stringResource(R.string.settings_theme_system)) })
        FilterChip(selected = current == ThemeMode.LIGHT, onClick = { onSelect(ThemeMode.LIGHT) }, label = { Text(stringResource(R.string.settings_theme_light)) })
        FilterChip(selected = current == ThemeMode.DARK, onClick = { onSelect(ThemeMode.DARK) }, label = { Text(stringResource(R.string.settings_theme_dark)) })
    }
}

@Composable
private fun SettingRow(
    title: String,
    description: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

@Composable
private fun OptionRow(
    title: String,
    current: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = true }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(text = current, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        HorizontalDivider()
    }
    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEachIndexed { index, option ->
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSelect(index)
                                expanded = false
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun PrayerSettingRow(type: PrayerType, enabled: Boolean, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = type.persianName,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
    HorizontalDivider()
}

@Composable
private fun PrayerSettingsDialog(
    type: PrayerType,
    enabled: Boolean,
    sound: SoundChoice,
    offset: Int,
    volume: Int,
    onEnabled: (Boolean) -> Unit,
    onSound: (SoundChoice) -> Unit,
    onOffset: (Int) -> Unit,
    onVolume: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(type.persianName) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.prayer_enabled), modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = onEnabled)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(stringResource(R.string.prayer_sound), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoundChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = sound == choice,
                            onClick = { onSound(choice) },
                            label = { Text(soundLabel(choice)) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.prayer_offset)}: ${offsetText(offset)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = offset.toFloat(),
                    onValueChange = { onOffset(it.toInt()) },
                    valueRange = -30f..30f,
                    steps = 59,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.settings_volume)}: ${volumeText(volume)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = volume.toFloat(),
                    onValueChange = { onVolume(it.toInt()) },
                    valueRange = 0f..100f,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.onboarding_continue)) }
        },
    )
}

@Composable
private fun soundLabel(choice: SoundChoice): String = when (choice) {
    SoundChoice.AZAN -> stringResource(R.string.sound_azan)
    SoundChoice.BEEP -> stringResource(R.string.sound_beep)
    SoundChoice.SILENT -> stringResource(R.string.sound_silent)
}

private fun offsetText(offset: Int): String = when {
    offset > 0 -> "+${ir.timeir.domain.format.PersianDigits.toPersian(offset)}"
    offset < 0 -> "−${ir.timeir.domain.format.PersianDigits.toPersian(-offset)}"
    else -> ir.timeir.domain.format.PersianDigits.toPersian(0)
}

@Composable
private fun volumeText(volume: Int): String =
    stringResource(
        R.string.settings_volume_value,
        ir.timeir.domain.format.PersianDigits.toPersian(volume),
    )
