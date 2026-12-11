package com.nuvio.app.features.auth

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

internal data class GlassRibbonsPalette(
    val glow: Color,
    val deep: Color,
    val ground: Color,
)

internal val CineBlueGlassRibbonsPalette = GlassRibbonsPalette(
    glow = Color(0xFF3B82F6),
    deep = Color(0xFF0E2A6B),
    ground = Color(0xFF040710),
)

@Composable
internal expect fun GlassRibbonsShaderSurface(
    time: Float,
    columns: Float,
    palette: GlassRibbonsPalette,
    modifier: Modifier = Modifier,
)

/**
 * Full-bleed animated Glass Ribbons backdrop modeled after the WebGL cylindrical-lens shader
 * in dark midnight/cobalt blue to match Cine Ultimate's visual identity.
 */
@Composable
internal fun GlassRibbonsBackground(
    modifier: Modifier = Modifier,
    palette: GlassRibbonsPalette = CineBlueGlassRibbonsPalette,
    columns: Float? = null,
    speed: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "glassRibbons")
    val ribbonTime by infiniteTransition.animateFloat(
        initialValue = 12f,
        targetValue = 612f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (600_000f / speed.coerceAtLeast(0.1f)).toInt(),
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ribbonTime",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.ground),
    ) {
        val resolvedCols = columns ?: if (maxWidth < 600.dp) 4f else 7f

        GlassRibbonsShaderSurface(
            time = ribbonTime,
            columns = resolvedCols,
            palette = palette,
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle atmospheric vignette so the floating glass card pops cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to palette.ground.copy(alpha = 0.28f),
                        0.45f to Color.Transparent,
                        1f to palette.ground.copy(alpha = 0.48f),
                    ),
                ),
        )

        content()
    }
}

/**
 * High-fidelity Compose Canvas fallback for Android API < 33, iOS, and Robolectric tests.
 * Draws waving cylindrical vertical glass ribbons with soft ambient dark-blue glow
 * and smooth curved glass highlights (without sharp background rays).
 */
@Composable
internal fun GlassRibbonsFallbackCanvas(
    time: Float,
    columns: Float,
    palette: GlassRibbonsPalette,
    modifier: Modifier = Modifier,
) {
    val ribbonPath = remember { Path() }
    val seamPath = remember { Path() }
    val innerGlowPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        drawRect(color = palette.ground)

        val colCount = columns.toInt().coerceIn(4, 9)
        val colWidth = w / colCount.toFloat()
        val steps = 24
        val t = time

        fun bendOffsetPx(ny: Float): Float {
            val yUp = 1f - ny
            val bend = 0.14 * sin(yUp * 2.1 + t * 0.35) + 0.045 * sin(yUp * 5.3 - t * 0.5)
            return (bend * h).toFloat()
        }

        // Soft drifting cobalt ambient glows behind the glass ribbons (no sharp rays)
        for (i in 0 until 4) {
            val fi = i.toFloat()
            val cx = w * (0.5f + 0.38f * sin(t * 0.13 + fi * 1.9).toFloat())
            val cy = h * (0.5f - 0.34f * cos(t * 0.11 + fi * 1.6).toFloat())
            val radius = maxOf(w, h) * 0.52f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.glow.copy(alpha = 0.24f),
                        palette.deep.copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }

        // Curved cylindrical glass ribbons whose shading follows each ribbon's exact S-curve
        for (col in -1..(colCount + 1)) {
            val baseLeft = col * colWidth
            val baseRight = (col + 1) * colWidth

            ribbonPath.reset()
            for (s in 0..steps) {
                val ny = s / steps.toFloat()
                val x = baseLeft - bendOffsetPx(ny)
                val y = ny * h
                if (s == 0) ribbonPath.moveTo(x, y) else ribbonPath.lineTo(x, y)
            }
            for (s in steps downTo 0) {
                val ny = s / steps.toFloat()
                val x = baseRight - bendOffsetPx(ny)
                val y = ny * h
                ribbonPath.lineTo(x, y)
            }
            ribbonPath.close()

            val pulse = 0.55f + 0.45f * sin(t * 0.42 + col * 1.15).toFloat()

            // Subtle dark glass body tint per ribbon
            drawPath(
                path = ribbonPath,
                color = palette.ground.copy(alpha = 0.46f - 0.10f * pulse),
            )

            // Soft curved cobalt shoulder glow following the exact ribbon curve
            innerGlowPath.reset()
            val shoulderOffset = colWidth * 0.14f
            for (s in 0..steps) {
                val ny = s / steps.toFloat()
                val x = baseLeft + shoulderOffset - bendOffsetPx(ny)
                val y = ny * h
                if (s == 0) innerGlowPath.moveTo(x, y) else innerGlowPath.lineTo(x, y)
            }
            drawPath(
                path = innerGlowPath,
                color = palette.deep.copy(alpha = 0.34f + 0.14f * pulse),
                style = Stroke(width = colWidth * 0.34f, cap = StrokeCap.Round),
            )
            drawPath(
                path = innerGlowPath,
                color = palette.glow.copy(alpha = 0.16f + 0.10f * pulse),
                style = Stroke(width = colWidth * 0.12f, cap = StrokeCap.Round),
            )

            // Crisp dark glass seam + soft specular edge line
            seamPath.reset()
            for (s in 0..steps) {
                val ny = s / steps.toFloat()
                val x = baseLeft - bendOffsetPx(ny)
                val y = ny * h
                if (s == 0) seamPath.moveTo(x, y) else seamPath.lineTo(x, y)
            }
            drawPath(
                path = seamPath,
                color = palette.glow.copy(alpha = 0.22f + 0.10f * pulse),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = seamPath,
                color = Color(0xFFDCEBFF).copy(alpha = 0.11f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = seamPath,
                color = palette.ground.copy(alpha = 0.94f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}
