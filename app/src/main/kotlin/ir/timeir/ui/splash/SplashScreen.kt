package ir.timeir.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.timeir.R
import ir.timeir.ui.theme.Nastaliq
import ir.timeir.ui.theme.Vazirmatn

/** Test tag of the animated startup splash screen. */
const val SPLASH_TEST_TAG = "splash-screen"

/** Minimum time the animated logo stays visible before the app content is shown. */
const val SPLASH_MIN_MS = 850L

/**
 * Animated startup logo shown until the persisted settings are loaded (and for
 * at least [SPLASH_MIN_MS]) so the user never sees a blank or wrong screen.
 */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val glow by transition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.60f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow",
    )
    val sway by transition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sway",
    )
    val entrance = remember { Animatable(0.72f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(SPLASH_TEST_TAG)
            .background(scheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(178.dp)
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                            alpha = glow
                        }
                        .background(
                            Brush.radialGradient(
                                listOf(scheme.primary.copy(alpha = 0.30f), scheme.secondary.copy(alpha = 0.10f), scheme.background.copy(alpha = 0f)),
                            ),
                            CircleShape,
                        ),
                )
                Image(
                    painter = painterResource(R.drawable.logo_splash),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .size(132.dp)
                        .graphicsLayer {
                            val s = entrance.value * pulse
                            scaleX = s
                            scaleY = s
                            rotationZ = sway
                        }
                        .shadow(18.dp, RoundedCornerShape(34.dp), clip = false)
                        .clip(RoundedCornerShape(34.dp))
                        .border(2.dp, scheme.surface.copy(alpha = 0.65f), RoundedCornerShape(34.dp)),
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.splash_brand),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = Nastaliq,
                    fontSize = 42.sp,
                    lineHeight = 66.sp,
                ),
                color = scheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(30.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp).padding(1.dp),
                strokeWidth = 2.5.dp,
                color = scheme.primary,
                trackColor = scheme.primaryContainer,
            )
        }
    }
}
