package io.github.abrammaged.rustify.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.sin
import kotlin.random.Random

private class Flake(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val radius: Float,
    val drift: Float,
    val phase: Float,
    val alpha: Float,
)

/**
 * Lightweight zero-allocation snow effect matching desktop Rustify's Snow toggle.
 */
@Composable
fun SnowOverlay(modifier: Modifier = Modifier) {
    val flakes = remember {
        val rng = Random(42)
        List(44) {
            Flake(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.035f + rng.nextFloat() * 0.065f,
                radius = 1.6f + rng.nextFloat() * 2.8f,
                drift = 0.012f + rng.nextFloat() * 0.02f,
                phase = rng.nextFloat() * 6.283f,
                alpha = 0.25f + rng.nextFloat() * 0.55f,
            )
        }
    }
    var frameSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                frameSec = (now - start) / 1_000_000L
            }
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = frameSec / 1000f
        val w = size.width
        val h = size.height
        for (f in flakes) {
            val y = ((f.yOffset + t * f.speed) % 1f) * h
            val x = ((f.xFrac + sin(t * 0.9f + f.phase) * f.drift + 1f) % 1f) * w
            drawCircle(
                color = Color.White.copy(alpha = f.alpha),
                radius = f.radius,
                center = Offset(x, y),
            )
        }
    }
}
