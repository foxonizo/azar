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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import ir.timeir.domain.format.PersianDigits
import ir.timeir.notification.AlarmPlayer
import ir.timeir.ui.prayer.CityPickerDialog
import ir.timeir.ui.theme.ThemeMode
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onOpenHealth: () -> Unit = {},
    viewModel: SettingsViewModel = appViewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    var cityPickerOpen by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var showImportConfirm by remember { mutableStateOf(false) }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            backupBusy = true
            Toast.makeText(context, context.getString(R.string.settings_backup_busy_export), Toast.LENGTH_SHORT).show()
            viewModel.exportBackup(uri) { result ->
                backupBusy = false
                val message = if (result.isSuccess) R.string.settings_backup_export_done else R.string.settings_backup_export_failed
                Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            showImportConfirm = true
        }
    }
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
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 2.dp),
            )
        }

        item {
            SettingsSection(stringResource(R.string.settings_appearance)) {
                ThemeSelector(settings.themeMode, viewModel::setTheme)
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_accessibility_section)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_text_size),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.settings_text_size_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            1f to R.string.settings_text_normal,
                            1.18f to R.string.settings_text_large,
                            1.35f to R.string.settings_text_xlarge,
                        ).forEach { (scale, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(settings.fontScale - scale) < 0.02f,
                                onClick = { viewModel.setFontScale(scale) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                }
                CardDivider()
                SettingRow(
                    title = stringResource(R.string.settings_high_contrast),
                    description = stringResource(R.string.settings_high_contrast_desc),
                ) {
                    Switch(
                        checked = settings.highContrast,
                        onCheckedChange = viewModel::setHighContrast,
                    )
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_widgets_section)) {
                WidgetAlphaRow(
                    alpha = settings.calendarWidgetAlpha,
                    onAlphaChange = viewModel::setCalendarWidgetAlpha,
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_notifications)) {
                SettingRow(
                    title = stringResource(R.string.settings_date_notification),
                    description = stringResource(R.string.settings_date_notification_desc),
                ) {
                    Switch(
                        checked = settings.dateNotificationEnabled,
                        onCheckedChange = viewModel::setDateNotification,
                    )
                }
                CardDivider()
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
        }

        item {
            SettingsSection(stringResource(R.string.settings_alarm_section)) {
                SettingRow(
                    title = stringResource(R.string.settings_alarm_sound),
                    description = stringResource(
                        R.string.settings_alarm_sound_desc,
                        AlarmPlayer.soundTitle(context, settings.alarmSoundUri),
                    ),
                ) {
                    TextButton(onClick = {
                        val defaultUri = Settings.System.DEFAULT_ALARM_ALERT_URI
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
                CardDivider()
                AlarmVolumeRow(
                    volume = settings.alarmVolume,
                    onVolumeChange = viewModel::setAlarmVolume,
                )
                CardDivider()
                SettingRow(
                    title = stringResource(R.string.settings_alarm_test),
                    description = stringResource(R.string.settings_alarm_test_desc),
                ) {
                    FilledTonalButton(onClick = {
                        AlarmPlayer.play(
                            context,
                            settings.alarmSoundUri,
                            maxDurationMs = 6_000,
                            volume = settings.alarmVolume,
                        )
                    }) {
                        Text(stringResource(R.string.settings_alarm_test_action))
                    }
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_reminders)) {
                SettingRow(
                    title = stringResource(R.string.settings_work_reminder),
                    description = stringResource(R.string.settings_work_reminder_desc),
                ) {
                    Switch(
                        checked = settings.workLogReminderEnabled,
                        onCheckedChange = viewModel::setWorkLogReminder,
                    )
                }
                CardDivider()
                SettingRow(
                    title = stringResource(R.string.settings_battery_optimization),
                    description = stringResource(R.string.settings_battery_optimization_desc),
                ) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }) { Text(stringResource(R.string.settings_battery_exempt)) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
                    val exactAllowed = alarmManager?.canScheduleExactAlarms() == true
                    CardDivider()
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
        }

        item {
            SettingsSection(stringResource(R.string.settings_prayer_section)) {
                SettingRow(
                    title = stringResource(R.string.settings_prayer_show),
                    description = stringResource(R.string.settings_prayer_show_desc),
                ) {
                    Switch(
                        checked = settings.prayerTimesEnabled,
                        onCheckedChange = viewModel::setPrayerTimesEnabled,
                    )
                }
                if (settings.prayerTimesEnabled) {
                    CardDivider()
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
        }

        item {
            SettingsSection(stringResource(R.string.settings_health_section)) {
                SettingRow(
                    title = stringResource(R.string.settings_health_show),
                    description = stringResource(R.string.settings_health_show_desc),
                ) {
                    Switch(
                        checked = settings.womenHealthEnabled,
                        onCheckedChange = viewModel::setWomenHealthEnabled,
                    )
                }
                if (settings.womenHealthEnabled) {
                    CardDivider()
                    SettingRow(title = stringResource(R.string.settings_health_open)) {
                        TextButton(onClick = onOpenHealth) {
                            Text(stringResource(R.string.settings_health_open_action))
                        }
                    }
                    CardDivider()
                    SettingRow(
                        title = stringResource(R.string.settings_health_period_reminder),
                        description = stringResource(R.string.settings_health_period_reminder_desc),
                    ) {
                        Switch(
                            checked = settings.periodReminderEnabled,
                            onCheckedChange = viewModel::setPeriodReminder,
                        )
                    }
                    CardDivider()
                    SettingRow(
                        title = stringResource(R.string.settings_health_pms_reminder),
                        description = stringResource(R.string.settings_health_pms_reminder_desc),
                    ) {
                        Switch(
                            checked = settings.pmsReminderEnabled,
                            onCheckedChange = viewModel::setPmsReminder,
                        )
                    }
                    CardDivider()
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
        }

        item {
            SettingsSection(stringResource(R.string.settings_calendar_section)) {
                SettingRow(
                    title = stringResource(R.string.settings_week_start),
                    description = stringResource(R.string.settings_week_start_desc),
                ) {}
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_backup_section)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = {
                            if (!backupBusy) {
                                runCatching { exportBackupLauncher.launch("azar-backup-${LocalDate.now()}.zip") }
                            }
                        },
                        enabled = !backupBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (backupBusy) R.string.settings_backup_busy_export else R.string.settings_backup_export,
                            ),
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            if (!backupBusy) {
                                runCatching {
                                    importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                }
                            }
                        },
                        enabled = !backupBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.settings_backup_import))
                    }
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_about)) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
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

    val importUri = pendingImportUri
    if (showImportConfirm && importUri != null) {
        AlertDialog(
            onDismissRequest = {
                if (!backupBusy) {
                    showImportConfirm = false
                    pendingImportUri = null
                }
            },
            title = { Text(stringResource(R.string.settings_backup_confirm_title)) },
            text = { Text(stringResource(R.string.settings_backup_confirm_body)) },
            confirmButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        showImportConfirm = false
                        backupBusy = true
                        Toast.makeText(context, context.getString(R.string.settings_backup_busy_import), Toast.LENGTH_SHORT).show()
                        viewModel.importBackup(importUri) { result ->
                            backupBusy = false
                            pendingImportUri = null
                            if (result.isSuccess) {
                                Toast.makeText(context, context.getString(R.string.settings_backup_import_done), Toast.LENGTH_LONG).show()
                                viewModel.restartAfterImport()
                            } else {
                                Toast.makeText(context, context.getString(R.string.settings_backup_import_failed), Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_backup_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupBusy,
                    onClick = {
                        showImportConfirm = false
                        pendingImportUri = null
                    },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun AlarmVolumeRow(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
) {
    var localVolume by remember(volume) { mutableFloatStateOf(volume) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.settings_alarm_volume),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.settings_alarm_volume_value,
                    PersianDigits.toPersian((localVolume * 100f).roundToInt()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = localVolume,
            onValueChange = { localVolume = it },
            onValueChangeFinished = { onVolumeChange(localVolume) },
            valueRange = 0f..1f,
            steps = 9,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun WidgetAlphaRow(
    alpha: Float,
    onAlphaChange: (Float) -> Unit,
) {
    var localAlpha by remember(alpha) { mutableFloatStateOf(alpha) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_calendar_widget_alpha),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.settings_calendar_widget_alpha_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(
                    R.string.settings_widget_alpha_value,
                    PersianDigits.toPersian((localAlpha * 100f).roundToInt()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = localAlpha,
            onValueChange = { localAlpha = it },
            onValueChangeFinished = { onAlphaChange(localAlpha) },
            valueRange = 0.2f..1f,
            steps = 7,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 2.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}

@Composable
private fun ThemeSelector(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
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
