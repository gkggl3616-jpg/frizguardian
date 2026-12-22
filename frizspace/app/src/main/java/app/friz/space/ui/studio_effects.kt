package app.friz.space.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

private val ice = Color(0xff76fff1)
private val violet = Color(0xff986aff)
private val directions = Array(196) { index ->
    val angle = index * 2.3999632f
    Offset(cos(angle), sin(angle))
}

internal fun Float.interval(start: Float, end: Float): Float {
    val fraction = ((this - start) / (end - start)).coerceIn(0f, 1f)
    return fraction * fraction * (3f - 2f * fraction)
}

internal fun DrawScope.star_flight(origin: Offset, radius: Float, phase: Float) {
    val travel = phase.interval(0f, 0.56f)
    val speed = sin(travel * 3.1415927f).coerceAtLeast(0f)

    for (index in directions.indices) {
        val depth = (index * 0.618034f + travel * 0.87f + phase * 0.09f) % 1f
        val distance = radius * (0.56f + depth * depth * 8f)
        val direction = directions[index]
        val head = origin + direction * distance
        val length = radius * (0.004f + speed * depth * depth * 0.93f)
        val color = if (index % 3 == 0) violet else ice
        val intensity = sin(depth * 3.1415927f) * (0.22f + speed * 0.68f)
        drawLine(color.copy(alpha = intensity.coerceIn(0f, 1f)), head, head - direction * length, radius * (0.003f + depth * 0.009f), StrokeCap.Round)
    }

    val converge = phase.interval(0.08f, 0.51f)
    val orbit = radius * (1.35f + (1f - converge) * 2.7f)
    val energy = phase.interval(0f, 0.22f) * (1f - phase.interval(0.62f, 0.99f) * 0.71f)

    repeat(3) { index ->
        val tilt = index * 60f + 105f * converge + phase * 38f
        val height = orbit * (0.28f + index * 0.07f)
        val start = origin - Offset(orbit, height)
        val bounds = Size(orbit * 2f, height * 2f)
        val brush = Brush.sweepGradient(listOf(Color.Transparent, violet.copy(alpha = energy), Color.Transparent, ice.copy(alpha = energy), Color.Transparent), origin)
        rotate(tilt, origin) {
            drawOval(brush, start, bounds, alpha = 0.24f, style = Stroke(radius * 0.043f))
            drawOval(brush, start, bounds, style = Stroke(radius * 0.009f))
        }
    }
}

internal fun DrawScope.light_burst(origin: Offset, radius: Float, phase: Float) {
    val impact = phase.interval(0.39f, 0.51f) * (1f - phase.interval(0.51f, 0.78f))
    if (impact <= 0f)
        return

    val wave = phase.interval(0.45f, 0.78f)
    drawCircle(ice.copy(alpha = impact * 0.55f), radius * (0.9f + wave * 2.6f), origin, style = Stroke(radius * 0.012f))
    val halo = radius * (1.3f + wave)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = impact * 0.86f), ice.copy(alpha = impact * 0.29f), Color.Transparent), origin, halo), halo, origin)
    val beam = Brush.horizontalGradient(listOf(Color.Transparent, ice, Color.White, ice, Color.Transparent), 0f, size.width)
    drawLine(beam, Offset(0f, origin.y), Offset(size.width, origin.y), radius * 0.018f, alpha = impact)
}
