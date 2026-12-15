package ir.timeir.ui.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.health.Mood
import ir.timeir.domain.health.Symptom
import java.time.LocalDate

/**
 * Day log dialog of the women's health tracker: bleeding level, mood, symptoms
 * and a free-form note for one day. Saving an entry with no flow, symptoms,
 * mood or note removes the day's log instead.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthDayDialog(
    date: LocalDate,
    initial: HealthLog?,
    onSave: (HealthLog) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var flow by remember { mutableStateOf(initial?.flow ?: FlowLevel.NONE) }
    var mood by remember { mutableStateOf(initial?.mood) }
    var symptoms by remember { mutableStateOf(initial?.symptoms?.toSet() ?: emptySet()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = maxHeight)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                // The fields scroll while the action buttons stay pinned to the
                // bottom of the dialog, so "ذخیره" is always reachable.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.health_day_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(date)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    SectionLabel(stringResource(R.string.health_day_flow))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowLevel.entries.forEach { level ->
                            FilterChip(
                                selected = flow == level,
                                onClick = { flow = level },
                                label = { Text(level.persianName) },
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.health_day_mood))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Mood.entries.forEach { option ->
                            FilterChip(
                                selected = mood == option,
                                onClick = { mood = if (mood == option) null else option },
                                label = { Text(option.persianName) },
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.health_day_symptoms))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Symptom.entries.forEach { symptom ->
                            FilterChip(
                                selected = symptom in symptoms,
                                onClick = {
                                    symptoms = if (symptom in symptoms) symptoms - symptom else symptoms + symptom
                                },
                                label = { Text(symptom.persianName) },
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.health_day_note))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text(stringResource(R.string.health_day_note_hint)) },
                        minLines = 2,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (initial != null) {
                        TextButton(
                            onClick = {
                                onClear()
                                onDismiss()
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.health_day_clear),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.health_day_cancel))
                    }
                    Button(
                        onClick = {
                            val ordered = Symptom.entries.filter { it in symptoms }
                            onSave(
                                HealthLog(
                                    date = date,
                                    flow = flow,
                                    symptoms = ordered,
                                    mood = mood,
                                    note = note.trim(),
                                ),
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(stringResource(R.string.health_day_save), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}
