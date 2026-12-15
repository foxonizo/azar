package ir.timeir.ui.health

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import ir.timeir.domain.health.CyclePhase

/**
 * Colors used for the cycle phases on the health calendar and the tiny health
 * dot of the main calendar. Each phase has a strong color and a soft container.
 */
object HealthPalette {

    private val lightPeriod = Color(0xFFE85C86)
    private val darkPeriod = Color(0xFFFF9DB8)
    private val lightPeriodSoft = Color(0xFFFFE3EB)
    private val darkPeriodSoft = Color(0xFF54243A)

    private val lightPredicted = Color(0xFFC96A8A)
    private val darkPredicted = Color(0xFFE6A6BC)
    private val lightPredictedSoft = Color(0xFFFFF0F5)
    private val darkPredictedSoft = Color(0xFF3B2029)

    private val lightFertile = Color(0xFF1F9E83)
    private val darkFertile = Color(0xFF6FE0C2)
    private val lightFertileSoft = Color(0xFFD9F6EE)
    private val darkFertileSoft = Color(0xFF174238)

    private val lightOvulation = Color(0xFF6D5DF6)
    private val darkOvulation = Color(0xFFB9AEFF)
    private val lightOvulationSoft = Color(0xFFECE9FF)
    private val darkOvulationSoft = Color(0xFF2E2860)

    private val lightPms = Color(0xFFD9842A)
    private val darkPms = Color(0xFFFFC285)
    private val lightPmsSoft = Color(0xFFFFEBD3)
    private val darkPmsSoft = Color(0xFF4F3319)

    @Composable
    private fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

    /** Strong color of a phase: legend dots, main-calendar dots, text on soft backgrounds. */
    @Composable
    fun phaseColor(phase: CyclePhase): Color = when (phase) {
        CyclePhase.PERIOD -> if (isDark()) darkPeriod else lightPeriod
        CyclePhase.PREDICTED_PERIOD -> if (isDark()) darkPredicted else lightPredicted
        CyclePhase.OVULATION -> if (isDark()) darkOvulation else lightOvulation
        CyclePhase.FERTILE -> if (isDark()) darkFertile else lightFertile
        CyclePhase.PMS -> if (isDark()) darkPms else lightPms
    }

    /** Soft container behind a day cell of [phase]. */
    @Composable
    fun phaseSoft(phase: CyclePhase): Color = when (phase) {
        CyclePhase.PERIOD -> if (isDark()) darkPeriodSoft else lightPeriodSoft
        CyclePhase.PREDICTED_PERIOD -> if (isDark()) darkPredictedSoft else lightPredictedSoft
        CyclePhase.OVULATION -> if (isDark()) darkOvulationSoft else lightOvulationSoft
        CyclePhase.FERTILE -> if (isDark()) darkFertileSoft else lightFertileSoft
        CyclePhase.PMS -> if (isDark()) darkPmsSoft else lightPmsSoft
    }
}
