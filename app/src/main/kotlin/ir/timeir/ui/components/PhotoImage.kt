package ir.timeir.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.timeir.di.appContainer

/**
 * Shows a photo stored in the app's [ir.timeir.data.PhotoStore].
 *
 * The bitmap is decoded off the main thread and cached in memory by the store,
 * so recomposing a list of cards does not decode again. A soft placeholder with
 * an image glyph is shown while loading or if the file is missing.
 */
@Composable
fun PhotoImage(
    photoId: String,
    modifier: Modifier = Modifier,
    corner: Dp = 18.dp,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    showBackground: Boolean = true,
) {
    val store = appContainer().photoStore
    var bitmap by remember(photoId) { mutableStateOf(store.cached(photoId)) }
    LaunchedEffect(photoId) {
        if (bitmap == null) bitmap = store.load(photoId)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .then(
                if (showBackground) {
                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = bitmap, label = "photo-$photoId") { image ->
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}
