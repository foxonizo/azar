package ir.azar.ui.journal

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import ir.azar.R
import ir.azar.domain.planner.JournalFont

/** The handwritten/cute font families the journal offers for text blocks. */
val LalezarFont: FontFamily = FontFamily(Font(R.font.lalezar))
val ArefRuqaaFont: FontFamily = FontFamily(Font(R.font.aref_ruqaa))

/** Maps a stored [JournalFont] to its Compose family. */
val JournalFont.family: FontFamily
    get() = when (this) {
        JournalFont.VAZIR -> ir.azar.ui.theme.Vazirmatn
        JournalFont.LALEZAR -> LalezarFont
        JournalFont.AREF -> ArefRuqaaFont
        JournalFont.NASTALIQ -> ir.azar.ui.theme.Nastaliq
    }
