package ir.timeir.ui.journal

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import ir.timeir.R
import ir.timeir.domain.planner.JournalFont

/** The handwritten/cute font families the journal offers for text blocks. */
val LalezarFont: FontFamily = FontFamily(Font(R.font.lalezar))
val ArefRuqaaFont: FontFamily = FontFamily(Font(R.font.aref_ruqaa))

/** Maps a stored [JournalFont] to its Compose family. */
val JournalFont.family: FontFamily
    get() = when (this) {
        JournalFont.VAZIR -> ir.timeir.ui.theme.Vazirmatn
        JournalFont.LALEZAR -> LalezarFont
        JournalFont.AREF -> ArefRuqaaFont
        JournalFont.NASTALIQ -> ir.timeir.ui.theme.Nastaliq
    }
