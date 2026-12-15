package ir.timeir.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.timeir.R
import ir.timeir.domain.calendar.JalaliDate
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.format.PersianDigits
import ir.timeir.domain.planner.JournalBlock
import ir.timeir.domain.planner.JournalBlockKind
import ir.timeir.domain.planner.JournalPage
import ir.timeir.ui.components.PhotoImage

/** Ink color used for a page's title, date and empty hint. */
private val PageInk = Color(0xFF4A4560)
private val PageMuted = Color(0xFF8A84A0)

/**
 * Renders one journal page inside its paper sheet: title, blocks and an
 * optional footer such as "صفحهٔ ۲ از ۵".
 *
 * Photos are shown in a white Polaroid frame with the user's rotation, width
 * and shadow settings; drawings are shown as transparent ink; videos show their
 * thumbnail and open a player when tapped.
 */
@Composable
fun JournalPageContent(
    page: JournalPage,
    modifier: Modifier = Modifier,
    footer: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = DateFormatters.jalaliWithWeekday(JalaliDate.fromGregorian(page.date)),
                style = MaterialTheme.typography.labelMedium,
                color = PageMuted,
                modifier = Modifier.weight(1f),
            )
            if (page.paper != ir.timeir.domain.planner.JournalPaper.PLAIN) {
                Text(
                    text = "✦",
                    color = PageMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        if (page.title.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = PageInk,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (page.blocks.isEmpty()) {
            Text(
                text = stringResource(R.string.journal_page_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = PageMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            page.blocks.forEach { block ->
                when (block.kind) {
                    JournalBlockKind.TEXT -> if (block.text.isNotBlank()) {
                        Text(
                            text = block.text,
                            style = journalTextStyle(block),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                        )
                    }

                    JournalBlockKind.PHOTO -> PhotoBlockView(block)
                    JournalBlockKind.DRAWING -> DrawingBlockView(block)
                    JournalBlockKind.VIDEO -> VideoBlockView(block)
                }
            }
        }

        if (footer != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = footer,
                style = MaterialTheme.typography.labelMedium,
                color = PageMuted,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PhotoBlockView(block: JournalBlock) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(block.widthFraction.coerceIn(0.25f, 1f))
                .graphicsLayer { rotationZ = block.rotation }
                .then(
                    if (block.shadow) {
                        Modifier.shadow(
                            elevation = 7.dp,
                            shape = RoundedCornerShape(3.dp),
                            clip = false,
                        )
                    } else {
                        Modifier
                    },
                )
                .background(Color.White, RoundedCornerShape(3.dp))
                .padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 9.dp),
        ) {
            PhotoImage(
                photoId = block.mediaId,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                corner = 2.dp,
                contentDescription = stringResource(R.string.journal_photo_of_page),
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (block.caption.isNotBlank()) {
                Text(
                    text = block.caption,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ArefRuqaaFont),
                    color = PageInk,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun DrawingBlockView(block: JournalBlock) {
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        PhotoImage(
            photoId = block.mediaId,
            modifier = Modifier
                .fillMaxWidth(block.widthFraction.coerceIn(0.25f, 1f))
                .graphicsLayer { rotationZ = block.rotation }
                .aspectRatio(0.8f),
            corner = 0.dp,
            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            contentDescription = stringResource(R.string.journal_drawing_title),
            showBackground = false,
        )
    }
}

@Composable
private fun VideoBlockView(block: JournalBlock) {
    var playing by remember(block.mediaId) { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(block.widthFraction.coerceIn(0.25f, 1f))
                .graphicsLayer { rotationZ = block.rotation }
                .then(
                    if (block.shadow) {
                        Modifier.shadow(7.dp, RoundedCornerShape(14.dp), clip = false)
                    } else {
                        Modifier
                    },
                )
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clickable { playing = true },
                contentAlignment = Alignment.Center,
            ) {
                PhotoImage(
                    photoId = block.thumbId,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    corner = 0.dp,
                    contentDescription = stringResource(R.string.journal_video_of_page),
                )
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.journal_play_video),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            if (block.caption.isNotBlank()) {
                Text(
                    text = block.caption,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ArefRuqaaFont),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (playing) {
        JournalVideoDialog(videoId = block.mediaId, onDismiss = { playing = false })
    }
}
