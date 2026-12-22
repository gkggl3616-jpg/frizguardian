package app.friz.space.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.friz.space.R

@Composable
fun machine_progress(status: String, progress: Int? = null) {
    val accent = MaterialTheme.colorScheme.primary
    val orbit = rememberInfiniteTransition(label = "Yörünge")
    val angle by orbit.animateFloat(0f, 360f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "Hareket")
    val colors = listOf(Color(0xff10323d), Color(0xff0a1321), Color(0xff060a12))
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(colors)), contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth * 0.55f, maxHeight * 0.38f, 238.dp)
        Column(Modifier.safeDrawingPadding().padding(horizontal = 24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("F R I Z S P A C E", color = Color.White, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
            Spacer(Modifier.height(diameter * 0.22f))
            Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2
                    val stroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(accent.copy(alpha = 0.09f), style = stroke)
                    drawCircle(accent.copy(alpha = 0.18f), radius * 0.83f, style = Stroke(1.dp.toPx()))
                    repeat(60) { tick ->
                        rotate(tick * 6f) {
                            val length = if (tick % 5 == 0) 0.08f else 0.035f
                            drawLine(accent.copy(alpha = 0.4f), Offset(radius, radius * 0.07f), Offset(radius, radius * (0.07f + length)), 1.dp.toPx())
                        }
                    }
                    val sweep = if (progress == null) 104f else 360f * progress / 100f
                    val start = if (progress == null) angle else -90f
                    drawArc(accent, start, sweep, false, style = stroke)
                    if (progress == null)
                        drawArc(Color(0xff829aff), start + 180f, 42f, false, style = stroke)
                }
                if (progress == null)
                    Image(painterResource(R.drawable.ic_frizspace), null, Modifier.fillMaxSize(0.48f).clip(CircleShape))
                else
                    Text("%$progress", fontSize = 29.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(diameter * 0.22f))
            Text(status, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text("İlk açılış uzun sürebilir. Bu ekranı açık tut.", color = Color(0xffa9bdcf), fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun machine_screen(image: Bitmap?, status: String, booted: Boolean, pointer: (Float, Float, Boolean) -> Unit, scan: () -> Unit, stop: () -> Unit, display_boot: (Boolean) -> Unit = {}) {
    var expanded by remember { mutableStateOf(false) }
    var details by remember(booted) { mutableStateOf(false) }
    val send by rememberUpdatedState(pointer)
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (image == null || (!booted && !details))
            machine_progress(status)
        else
            Image(image.asImageBitmap(), "Sanal ekran", Modifier.aspectRatio(image.width.toFloat() / image.height).pointerInput(image.width, image.height) {
                awaitEachGesture {
                    val first = awaitFirstDown()
                    var point = first.position
                    send(point.x / size.width, point.y / size.height, true)
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                            point = change.position
                            change.consume()
                            if (!change.pressed)
                                break

                            send(point.x / size.width, point.y / size.height, true)
                        }
                    } finally {
                        send(point.x / size.width, point.y / size.height, false)
                    }
                }
            })

        Box(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp)) {
            Surface(onClick = { expanded = true }, shape = CircleShape, color = Color(0xdd142739), modifier = Modifier.size(48.dp)) {
                Image(painterResource(R.drawable.ic_frizspace), "Sanal Android menüsü", Modifier.padding(7.dp).clip(CircleShape))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (!booted)
                    DropdownMenuItem(text = { Text(if (details) "Kuruluma dön" else "Açılış ayrıntıları") },
                        onClick = { details = !details; display_boot(details); expanded = false })
                DropdownMenuItem(text = { Text("FrizGuardian · Alan seç") }, enabled = image != null && booted, onClick = { expanded = false; scan() })
                DropdownMenuItem(text = { Text("Durdur", color = MaterialTheme.colorScheme.error) }, onClick = { expanded = false; stop() })
            }
        }
    }
}
