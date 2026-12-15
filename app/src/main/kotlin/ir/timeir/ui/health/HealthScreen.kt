package ir.timeir.ui.health

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ir.timeir.R
import ir.timeir.di.appViewModel
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.health.CycleCalculator
import ir.timeir.domain.health.CycleInsights
import ir.timeir.domain.health.CyclePhase
import ir.timeir.domain.health.CycleProfile
import ir.timeir.domain.health.HealthData
import ir.timeir.domain.health.HealthLog
import ir.timeir.ui.components.JalaliDatePickerDialog
import ir.timeir.ui.planner.PickerChip
import ir.timeir.ui.planner.SoftIconBadge
import ir.timeir.ui.theme.appTextStyle
import java.time.LocalDate

/** Test tags of the health screen and its calendar days (used by UI tests). */
const val HEALTH_SCREEN_TEST_TAG = "health-screen"
fun healthDayTestTag(date: LocalDate): String = "health-day-$date"

/**
 * Women's health tracker: today's cycle status and next predictions, a month
 * calendar colored by cycle phase (tap any day to log flow, mood, symptoms and
 * a note), editable cycle defaults, statistics and a legend.
 *
 * All calculations happen offline in [CycleCalculator]; the user's data is
 * stored only on this device.
 */
@Composable
fun HealthScreen(viewModel: HealthViewModel = appViewModel()) {
    val data by viewModel.data.collectAsState()
    val enabled by viewModel.enabled.collectAsState()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    val todayJalali = remember(today) { JalaliDate.fromGregorian(today) }
    val insights = remember(data, today) { CycleCalculator.analyze(data, today) }
    var year by rememberSaveable { mutableIntStateOf(todayJalali.year) }
    var month by rememberSaveable { mutableIntStateOf(todayJalali.month) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var showSetupPicker by remember { mutableStateOf(false) }
    var setupDate by remember { mutableStateOf<LocalDate?>(null) }
    val effectiveSetupDate = setupDate ?: today

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(HEALTH_SCREEN_TEST_TAG)
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SoftIconBadge(
                icon = Icons.Filled.Female,
                tint = MaterialTheme.colorScheme.secondary,
                background = MaterialTheme.colorScheme.secondaryContainer,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.health_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.health_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!enabled) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.health_disabled),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(18.dp),
                )
            }
            return@Column
        }

        if (!insights.hasData) {
            SetupCard(
                date = effectiveSetupDate,
                onPick = { showSetupPicker = true },
                onSave = {
                    val existing = data.logOn(effectiveSetupDate)
                    val log = when {
                        existing == null -> HealthLog(date = effectiveSetupDate, flow = FlowLevelDefault)
                        existing.isPeriodDay -> existing
                        else -> existing.copy(flow = FlowLevelDefault)
                    }
                    viewModel.saveLog(log)
                },
            )
        } else {
            TodayCard(insights = insights)
        }

        ProfileCard(
            profile = data.profile,
            onCycleChange = { viewModel.setProfile(it, data.profile.periodLength) },
            onPeriodChange = { viewModel.setProfile(data.profile.cycleLength, it) },
        )

        HealthCalendarCard(
            year = year,
            month = month,
            today = today,
            insights = insights,
            data = data,
            onPrev = {
                if (month == 1) {
                    month = 12
                    year -= 1
                } else {
                    month -= 1
                }
            },
            onNext = {
                if (month == 12) {
                    month = 1
                    year += 1
                } else {
                    month += 1
                }
            },
            onSelectDay = { date -> selectedDate = date },
        )

        if (insights.hasData) {
            StatsCard(insights = insights)
        }

        LegendCard()

        Text(
            text = stringResource(R.string.health_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }

    if (showSetupPicker) {
        JalaliDatePickerDialog(
            initial = effectiveSetupDate,
            onPick = {
                setupDate = it
                showSetupPicker = false
            },
            onDismiss = { showSetupPicker = false },
        )
    }

    selectedDate?.let { date ->
        HealthDayDialog(
            date = date,
            initial = data.logOn(date),
            onSave = { log -> viewModel.saveLog(log) },
            onClear = { viewModel.clearLog(date) },
            onDismiss = { selectedDate = null },
        )
    }
}

/** Flow assigned when the user logs a period start from the setup card. */
private val FlowLevelDefault = ir.timeir.domain.health.FlowLevel.MEDIUM

@Composable
private fun SetupCard(date: LocalDate, onPick: () -> Unit, onSave: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.health_setup_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.health_setup_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onTertiaryContainer.copy(alpha = 0.85f),
            )
            PickerChip(
                icon = Icons.Filled.CalendarMonth,
                text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(date)),
                onClick = onPick,
                tint = scheme.tertiary,
                container = scheme.surface.copy(alpha = 0.7f),
            )
            Button(onClick = onSave, shape = RoundedCornerShape(16.dp)) {
                Text(stringResource(R.string.health_setup_action), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TodayCard(insights: CycleInsights) {
    val scheme = MaterialTheme.colorScheme
    val onCard = scheme.onPrimary
    val start = insights.upcomingPeriodStart ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.secondary)))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.health_today_status_prefix) + " · " + phaseLabel(insights),
                style = MaterialTheme.typography.labelLarge,
                color = onCard.copy(alpha = 0.85f),
            )
            Text(
                text = stringResource(
                    R.string.health_cycle_day,
                    PersianDigits.toPersian(insights.currentCycleDay ?: 1),
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = onCard,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.health_next_period),
                style = MaterialTheme.typography.labelLarge,
                color = onCard.copy(alpha = 0.85f),
            )
            Text(
                text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(start)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = onCard,
            )
            val days = insights.daysUntilUpcomingPeriod ?: 0L
            val countdown = when {
                insights.isLate -> stringResource(R.string.health_late, PersianDigits.toPersian(insights.lateDays))
                days == 0L -> stringResource(R.string.health_next_period_today)
                days == 1L -> stringResource(R.string.health_next_period_tomorrow)
                else -> stringResource(R.string.health_next_period_in, PersianDigits.toPersian(days))
            }
            Text(
                text = countdown,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = onCard.copy(alpha = 0.92f),
            )
            HorizontalDivider(
                color = onCard.copy(alpha = 0.2f),
                modifier = Modifier.padding(vertical = 8.dp),
            )
            InfoLine(
                label = stringResource(R.string.health_ovulation),
                value = insights.nextOvulation?.let { shortDate(it) },
            )
            InfoLine(
                label = stringResource(R.string.health_fertile_window),
                value = rangeLabel(insights.nextFertileStart, insights.nextFertileEnd),
            )
            InfoLine(
                label = stringResource(R.string.health_pms_window),
                value = rangeLabel(insights.nextPmsStart, insights.nextPmsEnd),
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String?) {
    val onCard = MaterialTheme.colorScheme.onPrimary
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = onCard.copy(alpha = 0.85f),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = onCard,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun ProfileCard(profile: CycleProfile, onCycleChange: (Int) -> Unit, onPeriodChange: (Int) -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.health_profile_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )
            NumberStepper(
                label = stringResource(R.string.health_cycle_length),
                value = profile.cycleLength,
                range = CycleProfile.MIN_CYCLE_LENGTH..CycleProfile.MAX_CYCLE_LENGTH,
                onValueChange = onCycleChange,
            )
            NumberStepper(
                label = stringResource(R.string.health_period_length),
                value = profile.periodLength,
                range = CycleProfile.MIN_PERIOD_LENGTH..CycleProfile.MAX_PERIOD_LENGTH,
                onValueChange = onPeriodChange,
            )
        }
    }
}

@Composable
private fun NumberStepper(label: String, value: Int, range: IntRange, onValueChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = { if (value > range.first) onValueChange(value - 1) }, enabled = value > range.first) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.health_decrease))
        }
        Text(
            text = stringResource(R.string.health_days, PersianDigits.toPersian(value)),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 58.dp),
        )
        IconButton(onClick = { if (value < range.last) onValueChange(value + 1) }, enabled = value < range.last) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.health_increase))
        }
    }
}

@Composable
private fun HealthCalendarCard(
    year: Int,
    month: Int,
    today: LocalDate,
    insights: CycleInsights,
    data: HealthData,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val first = remember(year, month) { JalaliDate(year, month, 1) }
    val leading = first.weekday.ordinal
    val daysInMonth = first.monthLength
    val weeks = (leading + daysInMonth + 6) / 7
    val weekdays = stringArrayResource(R.array.weekday_short)

    // Resolve the dates, cycle phases and logged-day flags of the whole month
    // once per data/month change instead of re-walking all prediction windows
    // for every cell on every recomposition.
    val monthInfo = remember(year, month, insights, data) {
        val dates = HashMap<Int, LocalDate>(daysInMonth)
        val phases = HashMap<LocalDate, CyclePhase?>(daysInMonth)
        val logged = HashSet<LocalDate>()
        for (dayOfMonth in 1..daysInMonth) {
            val date = JalaliDate(year, month, dayOfMonth).toGregorian()
            dates[dayOfMonth] = date
            phases[date] = insights.primaryPhaseOn(date)
            if (data.logOn(date) != null) logged += date
        }
        HealthMonthInfo(dates = dates, primaryPhases = phases, loggedDays = logged)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = scheme.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrev) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.picker_prev_month),
                    )
                }
                Text(
                    text = "${CalendarNames.jalaliMonths[month - 1]} ${PersianDigits.toPersian(year)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onNext) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.picker_next_month),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                weekdays.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (index == 6) scheme.error else scheme.onSurfaceVariant,
                    )
                }
            }
            repeat(weeks) { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val dayNumber = week * 7 + col - leading + 1
                        if (dayNumber in 1..daysInMonth) {
                            val date = monthInfo.dates.getValue(dayNumber)
                            HealthDayCell(
                                date = date,
                                day = dayNumber,
                                primary = monthInfo.primaryPhases[date],
                                hasLog = date in monthInfo.loggedDays,
                                isToday = date == today,
                                isFriday = col == 6,
                                onClick = { onSelectDay(date) },
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).height(46.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Per-month lookup tables for the health calendar grid (computed once per month/data change). */
private data class HealthMonthInfo(
    val dates: Map<Int, LocalDate>,
    val primaryPhases: Map<LocalDate, CyclePhase?>,
    val loggedDays: Set<LocalDate>,
)

@Composable
private fun RowScope.HealthDayCell(
    date: LocalDate,
    day: Int,
    primary: CyclePhase?,
    hasLog: Boolean,
    isToday: Boolean,
    isFriday: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background = when (primary) {
        null -> Color.Transparent
        CyclePhase.PERIOD -> HealthPalette.phaseColor(CyclePhase.PERIOD)
        else -> HealthPalette.phaseSoft(primary)
    }
    val foreground = when (primary) {
        null -> if (isFriday) scheme.error else scheme.onSurface
        CyclePhase.PERIOD -> Color.White
        else -> HealthPalette.phaseColor(primary)
    }
    Box(
        modifier = Modifier.weight(1f).height(46.dp).padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(background)
                .then(
                    if (isToday) {
                        Modifier.border(
                            width = 2.dp,
                            color = if (primary == CyclePhase.PERIOD) scheme.onSurface else scheme.primary,
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .clickable(onClick = onClick)
                .testTag(healthDayTestTag(date)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = PersianDigits.toPersian(day),
                    style = appTextStyle(
                        size = 16,
                        lineHeight = 18,
                        weight = if (isToday || primary == CyclePhase.OVULATION) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = foreground,
                    maxLines = 1,
                )
                if (hasLog) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (primary == CyclePhase.PERIOD) Color.White else scheme.onSurfaceVariant),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsCard(insights: CycleInsights) {
    val stats = insights.stats
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.health_stats_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = stringResource(R.string.health_stat_avg_cycle),
                    value = stringResource(R.string.health_days, PersianDigits.toPersian(stats.averageCycleLength)),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = stringResource(R.string.health_stat_avg_period),
                    value = stringResource(R.string.health_days, PersianDigits.toPersian(stats.averagePeriodLength)),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    label = stringResource(R.string.health_stat_variation),
                    value = stringResource(R.string.health_days, PersianDigits.toPersian(stats.cycleVariation)),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    label = stringResource(R.string.health_stat_episodes),
                    value = PersianDigits.toPersian(stats.episodes),
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = if (stats.usesObservedCycle) {
                    stringResource(
                        R.string.health_stat_observed_note,
                        PersianDigits.toPersian(stats.observedCycles),
                    )
                } else {
                    stringResource(R.string.health_stat_default_note)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegendCard() {
    val phases = listOf(
        CyclePhase.PERIOD,
        CyclePhase.PREDICTED_PERIOD,
        CyclePhase.FERTILE,
        CyclePhase.OVULATION,
        CyclePhase.PMS,
    )
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                phases.forEach { phase ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(HealthPalette.phaseColor(phase)),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = when (phase) {
                                CyclePhase.PERIOD -> stringResource(R.string.health_legend_period)
                                CyclePhase.PREDICTED_PERIOD -> stringResource(R.string.health_legend_predicted)
                                CyclePhase.FERTILE -> stringResource(R.string.health_legend_fertile)
                                CyclePhase.OVULATION -> stringResource(R.string.health_legend_ovulation)
                                CyclePhase.PMS -> stringResource(R.string.health_legend_pms)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.health_calendar_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun phaseLabel(insights: CycleInsights): String = when (insights.primaryTodayPhase) {
    CyclePhase.PERIOD -> stringResource(R.string.health_phase_period)
    CyclePhase.PREDICTED_PERIOD -> stringResource(R.string.health_phase_predicted)
    CyclePhase.OVULATION -> stringResource(R.string.health_phase_ovulation)
    CyclePhase.FERTILE -> stringResource(R.string.health_phase_fertile)
    CyclePhase.PMS -> stringResource(R.string.health_phase_pms)
    null -> stringResource(
        if ((insights.currentCycleDay ?: 1) <= CycleProfile.LUTEAL_PHASE) {
            R.string.health_phase_follicular
        } else {
            R.string.health_phase_luteal
        },
    )
}

@Composable
private fun shortDate(date: LocalDate): String =
    DateFormatters.jalaliDayMonth(JalaliDate.fromGregorian(date))

@Composable
private fun rangeLabel(start: LocalDate?, end: LocalDate?): String? {
    if (start == null || end == null) return null
    return "${shortDate(start)} تا ${shortDate(end)}"
}
