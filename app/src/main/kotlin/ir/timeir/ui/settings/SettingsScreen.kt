package ir.timeir.ui.settings

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import ir.timeir.di.appViewModel
import ir.timeir.notification.AlarmPlayer
import ir.timeir.ui.prayer.CityPickerDialog
import ir.timeir.ui.theme.ThemeMode

@Composable
fun SettingsScreen(
    onOpenHealth: () -> Unit = {},
    viewModel: SettingsViewModel = appViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    var cityPickerOpen by remember { mutableStateOf(false) }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val picked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            viewModel.setAlarmSoundUri(picked?.toString().orEmpty())
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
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

        item { SectionHeader(stringResource(R.string.settings_reminders)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_reminder_test),
                description = stringResource(R.string.settings_reminder_test_desc),
            ) {
                FilledTonalButton(onClick = {
                    if (!viewModel.sendTestReminder()) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.settings_notifications_blocked),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }) {
                    Text(stringResource(R.string.settings_reminder_test_action))
                }
            }
        }
        item {
            SettingRow(
                title = stringResource(R.string.settings_alarm_sound),
                description = stringResource(
                    R.string.settings_alarm_sound_desc,
                    AlarmPlayer.soundTitle(context, settings.alarmSoundUri),
                ),
            ) {
                TextButton(onClick = {
                    val defaultUri = android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
                    val currentUri = settings.alarmSoundUri.takeIf { it.isNotBlank() }
                        ?.let(Uri::parse) ?: defaultUri
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_TITLE,
                            context.getString(R.string.settings_alarm_sound_pick_title),
                        )
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
                    }
                    runCatching { ringtonePicker.launch(intent) }
                }) {
                    Text(stringResource(R.string.settings_alarm_sound_pick))
                }
            }
        }
        item {
            SettingRow(
                title = stringResource(R.string.settings_alarm_test),
                description = stringResource(R.string.settings_alarm_test_desc),
            ) {
                FilledTonalButton(onClick = {
                    AlarmPlayer.play(context, settings.alarmSoundUri, maxDurationMs = 6_000)
                }) {
                    Text(stringResource(R.string.settings_alarm_test_action))
                }
            }
        }
        item {
            SettingRow(
                title = stringResource(R.string.settings_work_reminder),
                description = stringResource(R.string.settings_work_reminder_desc),
            ) {
                Switch(
                    checked = settings.workLogReminderEnabled,
                    onCheckedChange = viewModel::setWorkLogReminder,
                )
            }
        }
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

        item { SectionHeader(stringResource(R.string.settings_prayer_section)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_prayer_show),
                description = stringResource(R.string.settings_prayer_show_desc),
            ) {
                Switch(
                    checked = settings.prayerTimesEnabled,
                    onCheckedChange = viewModel::setPrayerTimesEnabled,
                )
            }
        }
        if (settings.prayerTimesEnabled) {
            item {
                SettingRow(
                    title = stringResource(R.string.settings_prayer_city),
                    description = stringResource(R.string.settings_prayer_city_desc),
                ) {
                    TextButton(onClick = { cityPickerOpen = true }) {
                        Text(viewModel.cityName(settings.prayerCityId))
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_health_section)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_health_show),
                description = stringResource(R.string.settings_health_show_desc),
            ) {
                Switch(
                    checked = settings.womenHealthEnabled,
                    onCheckedChange = viewModel::setWomenHealthEnabled,
                )
            }
        }
        if (settings.womenHealthEnabled) {
            item {
                SettingRow(title = stringResource(R.string.settings_health_open)) {
                    TextButton(onClick = onOpenHealth) {
                        Text(stringResource(R.string.settings_health_open_action))
                    }
                }
            }
            item {
                SettingRow(
                    title = stringResource(R.string.settings_health_period_reminder),
                    description = stringResource(R.string.settings_health_period_reminder_desc),
                ) {
                    Switch(
                        checked = settings.periodReminderEnabled,
                        onCheckedChange = viewModel::setPeriodReminder,
                    )
                }
            }
            item {
                SettingRow(
                    title = stringResource(R.string.settings_health_pms_reminder),
                    description = stringResource(R.string.settings_health_pms_reminder_desc),
                ) {
                    Switch(
                        checked = settings.pmsReminderEnabled,
                        onCheckedChange = viewModel::setPmsReminder,
                    )
                }
            }
            item {
                SettingRow(
                    title = stringResource(R.string.settings_health_fertility_reminder),
                    description = stringResource(R.string.settings_health_fertility_reminder_desc),
                ) {
                    Switch(
                        checked = settings.fertilityReminderEnabled,
                        onCheckedChange = viewModel::setFertilityReminder,
                    )
                }
            }
        }

        item { SectionHeader(stringResource(R.string.settings_calendar_section)) }
        item {
            SettingRow(
                title = stringResource(R.string.settings_week_start),
                description = stringResource(R.string.settings_week_start_desc),
            ) {}
        }

        item { SectionHeader(stringResource(R.string.settings_about)) }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = stringResource(R.string.about_data_source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (cityPickerOpen) {
        CityPickerDialog(
            currentCityId = settings.prayerCityId,
            onPick = { cityId ->
                viewModel.setPrayerCity(cityId)
                cityPickerOpen = false
            },
            onDismiss = { cityPickerOpen = false },
            searchCities = viewModel::searchCities,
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
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun ThemeSelector(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = current == ThemeMode.SYSTEM,
            onClick = { onSelect(ThemeMode.SYSTEM) },
            label = { Text(stringResource(R.string.settings_theme_system)) },
        )
        FilterChip(
            selected = current == ThemeMode.LIGHT,
            onClick = { onSelect(ThemeMode.LIGHT) },
            label = { Text(stringResource(R.string.settings_theme_light)) },
        )
        FilterChip(
            selected = current == ThemeMode.DARK,
            onClick = { onSelect(ThemeMode.DARK) },
            label = { Text(stringResource(R.string.settings_theme_dark)) },
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    description: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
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
