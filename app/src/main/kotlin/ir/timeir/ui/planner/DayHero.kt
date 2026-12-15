package ir.timeir.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.timeir.R
import ir.timeir.domain.calendar.HijriCalendar
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.calendar.Weekday
import ir.timeir.domain.event.EventOccurrence
import ir.timeir.domain.format.CalendarNames
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.ui.theme.Vazirmatn

/** The pastel hero with the Shamsi day, weekday, Gregorian/Hijri dates and holiday. */
@Composable
fun DayHero(jalali: JalaliDate, events: List<EventOccurrence>) {
    val gregorian = jalali.toGregorian()
    val hijri = HijriCalendar.fromGregorian(gregorian)
    val holiday = events.firstOrNull { it.rule.isHoliday }
    val isRedDay = jalali.weekday == Weekday.FRIDAY || holiday != null
    val scheme = MaterialTheme.colorScheme
    val gradient = Brush.linearGradient(
        listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(gradient)
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(82.dp),
            ) {
                Text(
                    text = PersianDigits.toPersian(jalali.day),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = Vazirmatn,
                        fontWeight = FontWeight.Bold,
                        fontSize = 54.sp,
                        lineHeight = 62.sp,
                    ),
                    color = if (isRedDay) scheme.error else scheme.primary,
                    maxLines = 1,
                )
                Text(
                    text = "${CalendarNames.jalaliMonths[jalali.month - 1]} ${PersianDigits.toPersian(jalali.year)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = jalali.weekday.persianName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isRedDay) scheme.error else scheme.onSurface,
                )
                HeroPill(text = "${stringResource(R.string.gregorian_label)}: ${DateFormatters.gregorian(gregorian)}")
                HeroPill(text = "${stringResource(R.string.hijri_label)}: ${DateFormatters.hijri(hijri)}")
                holiday?.let {
                    HeroPill(
                        text = "${stringResource(R.string.holiday_label)} · ${it.rule.title}",
                        container = scheme.error.copy(alpha = 0.14f),
                        content = scheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPill(
    text: String,
    container: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    content: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(shape = CircleShape, color = container) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}
