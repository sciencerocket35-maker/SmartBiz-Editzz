package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BrandEmblem
import com.example.ui.components.CreatorCreditFooter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val haloScale = remember { Animatable(0.4f) }
    val haloAlpha = remember { Animatable(0f) }
    val docProgress = remember { Animatable(0f) }
    val linesProgress = remember { Animatable(0f) }
    val nibProgress = remember { Animatable(0f) }
    val inkPulse = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(24f) }
    val creditAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Beat 1: ambient spotlight + document emblem spring in
        launch {
            haloAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            haloScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
        }
        launch {
            docProgress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
        }
        // Beat 2: ruled ink lines reveal
        launch {
            delay(220)
            linesProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        // Beat 3: fountain-pen nib sweeps cleanly onto the page + tip pulse
        launch {
            delay(320)
            nibProgress.animateTo(1f, spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMediumLow))
            inkPulse.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        // Beat 4: wordmark & tagline glide up smoothly
        launch {
            delay(560)
            launch { titleAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
            titleOffsetY.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
        }
        // Beat 5: "created by shubham" credit fades up gracefully at bottom
        launch {
            delay(850)
            creditAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
        delay(1900)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF061B38),
                        Color(0xFF0A2A56),
                        Color(0xFF07213F)
                    )
                )
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onFinished
            )
            .safeDrawingPadding()
            .testTag("splash_screen")
    ) {
        // Soft ambient studio halo behind emblem
        Canvas(
            modifier = Modifier
                .size(320.dp)
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleX = haloScale.value
                    scaleY = haloScale.value
                    alpha = haloAlpha.value
                }
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF14B8A6).copy(alpha = 0.24f),
                        Color(0xFF0B63CE).copy(alpha = 0.22f),
                        Color.Transparent
                    )
                )
            )
        }

        // Centered Logo + Wordmark
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandEmblem(
                size = 112.dp,
                badgeAlpha = docProgress.value.coerceIn(0f, 1f),
                docProgress = docProgress.value,
                linesProgress = linesProgress.value,
                nibProgress = nibProgress.value,
                inkPulse = inkPulse.value,
                showContainer = true
            )

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
            ) {
                Text(
                    text = "SmartBiz editz",
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pro Text & PDF Studio",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFF93C5FD)
                )
            }
        }

        // Bottom Attribution Credit
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .alpha(creditAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CreatorCreditFooter(
                textColor = Color.White.copy(alpha = 0.72f)
            )
            Text(
                text = "Tap anywhere to continue",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.36f)
            )
        }
    }
}
