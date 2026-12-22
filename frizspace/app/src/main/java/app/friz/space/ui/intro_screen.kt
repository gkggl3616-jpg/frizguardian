package app.friz.space.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.friz.space.R
import androidx.compose.ui.graphics.drawscope.clipPath

private val mint_light = Color(0xff91f9e6)
private val blue_light = Color(0xff6684ff)
private val midnight = Color(0xff070b14)

@Composable
fun intro_screen(finished: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 3800, easing = LinearEasing))
        finished()
    }

    val phase = progress.value

    Box(Modifier.fillMaxSize().background(midnight)) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val radius = size.minDimension * 0.19f
            val reveal = phase.interval(0.27f, 0.53f)
            val glow = (0.3f + reveal * 0.7f)

            drawRect(
                Brush.radialGradient(listOf(Color(0xff24365e).copy(alpha = glow), midnight), center, size.maxDimension * 0.56f)
            )

            star_flight(center, radius, phase)

            val orbit = radius * 1.45f

            drawCircle(blue_light.copy(alpha = 0.13f * reveal), radius = orbit * 1.22f, center = center, style = Stroke(1.dp.toPx()))
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, blue_light.copy(alpha = reveal * 0.65f), mint_light.copy(alpha = reveal), Color.Transparent), center),
                startAngle = -125f + phase * 180f,
                sweepAngle = 225f,
                useCenter = false,
                topLeft = Offset(center.x - orbit, center.y - orbit),
                size = Size(orbit * 2f, orbit * 2f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )

            drawCircle(Brush.radialGradient(listOf(mint_light.copy(alpha = 0.20f * reveal), Color.Transparent), center, radius * 1.7f), radius = radius * 1.7f, center = center)

            val scale = radius / 24f * (0.75f + reveal * 0.25f)
            fun point(x: Float, y: Float) = Offset(center.x + (x - 24f) * scale, center.y + (y - 24f) * scale)

            val frame = Path().apply {
                val vertices = listOf(point(24f, 2f), point(44f, 13f), point(44f, 35f), point(24f, 46f), point(4f, 35f), point(4f, 13f))
                moveTo(vertices.first().x, vertices.first().y)
                vertices.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }

            drawPath(frame, Brush.linearGradient(listOf(mint_light.copy(alpha = 0.12f * reveal), blue_light.copy(alpha = 0.06f * reveal)), point(4f, 2f), point(44f, 46f)))
            drawPath(frame, Brush.linearGradient(listOf(mint_light.copy(alpha = reveal), blue_light.copy(alpha = reveal)), point(4f, 2f), point(44f, 46f)), style = Stroke(2.2.dp.toPx()))

            val mark = Path().apply {
                val vertices = listOf(point(15f, 13f), point(34f, 13f), point(29f, 19f), point(22f, 19f), point(22f, 23f), point(30f, 23f), point(26f, 28f), point(22f, 28f), point(22f, 36f), point(15f, 32f))
                moveTo(vertices.first().x, vertices.first().y)
                vertices.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }

            drawPath(mark, Brush.linearGradient(listOf(Color.White.copy(alpha = reveal), mint_light.copy(alpha = reveal * 0.92f), blue_light.copy(alpha = reveal)), point(16f, 13f), point(32f, 35f)))

            val sweep = phase.interval(0.54f, 0.86f)
            if (sweep > 0f && sweep < 1f) {
                val beam = center.x + radius * (sweep * 3f - 1.5f)
                clipPath(mark) {
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White, Color.Transparent), Offset(beam, center.y), Offset(beam + radius * 0.32f, center.y + radius * 0.12f)))
                }
            }

            light_burst(center, radius, phase)
        }

        val title = phase.interval(0.46f, 0.71f)
        Text(
            stringResource(R.string.studio_name),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (10f - title * 5f).sp,
            modifier = Modifier.align(Alignment.Center).offset(y = 128.dp)
                .graphicsLayer {
                    alpha = title
                    translationY = (1f - title) * 32.dp.toPx()
                    scaleX = 0.82f + title * 0.18f
                    scaleY = scaleX
                }
        )

        TextButton(onClick = finished, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp)) {
            Text(stringResource(R.string.intro_skip), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
