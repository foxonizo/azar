package ir.timeir.ui.planner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ir.timeir.domain.planner.TaskColor

/** Pastel accents used by task cards, checkboxes and dots. */
object TaskPalette {

    private val lightAccent = mapOf(
        TaskColor.VIOLET to Color(0xFF6D5DF6),
        TaskColor.ROSE to Color(0xFFE85C86),
        TaskColor.PEACH to Color(0xFFE08A2C),
        TaskColor.MINT to Color(0xFF1FA98A),
        TaskColor.SKY to Color(0xFF2F8FE0),
    )

    private val darkAccent = mapOf(
        TaskColor.VIOLET to Color(0xFFB9AEFF),
        TaskColor.ROSE to Color(0xFFFF9DB8),
        TaskColor.PEACH to Color(0xFFFFC285),
        TaskColor.MINT to Color(0xFF6FE0C2),
        TaskColor.SKY to Color(0xFF8CCBFF),
    )

    private val lightSoft = mapOf(
        TaskColor.VIOLET to Color(0xFFECE9FF),
        TaskColor.ROSE to Color(0xFFFFE3EB),
        TaskColor.PEACH to Color(0xFFFFEBD3),
        TaskColor.MINT to Color(0xFFD9F6EE),
        TaskColor.SKY to Color(0xFFDCEFFF),
    )

    private val darkSoft = mapOf(
        TaskColor.VIOLET to Color(0xFF2E2860),
        TaskColor.ROSE to Color(0xFF54243A),
        TaskColor.PEACH to Color(0xFF4F3319),
        TaskColor.MINT to Color(0xFF174238),
        TaskColor.SKY to Color(0xFF1A3A5A),
    )

    /** True when the app is currently using the dark palette. */
    @Composable
    fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** Strong accent: checkbox fill, time chips, small bars. */
    @Composable
    fun accent(color: TaskColor): Color = if (isDark()) darkAccent.getValue(color) else lightAccent.getValue(color)

    /** Soft tint: task card background. */
    @Composable
    fun soft(color: TaskColor): Color = if (isDark()) darkSoft.getValue(color) else lightSoft.getValue(color)

    /** Text color with enough contrast on [soft]. */
    @Composable
    fun onSoft(color: TaskColor): Color = if (isDark()) Color(0xFFF1EDFF) else Color(0xFF221D3A)

    /**
     * Color of the estimated-time pill on work cards. A neutral slate that is
     * intentionally outside the five task accents, so the actual logged time
     * (drawn in the task's accent color) and the estimate never look alike.
     */
    @Composable
    fun estimateTint(): Color = if (isDark()) Color(0xFFC9D4EA) else Color(0xFF44546F)

    /** Pill background for the estimate, matching [estimateTint]. */
    @Composable
    fun estimateContainer(): Color = if (isDark()) Color(0xFF39445C) else Color(0xFFE7ECF5)
}
