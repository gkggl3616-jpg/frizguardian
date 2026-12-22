package app.friz.space.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import app.friz.space.vm.metrics_t
import kotlin.math.roundToInt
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
fun machine_screen(image: Bitmap?, status: String, booted: Boolean, pointer: (Float, Float, Boolean) -> Unit, scan: () -> Unit, stop: () -> Unit, display_boot: (Boolean) -> Unit = {},
    paused: Boolean = false, suspend_guest: (Boolean) -> Unit = {}, restart: () -> Unit = {}, power: () -> Unit = {},
    metrics: metrics_t = metrics_t(), thermal: Int = 0
) {
    var expanded by remember { mutableStateOf(false) }
    var diagnostics by remember { mutableStateOf(false) }
    var details by remember(booted) { mutableStateOf(false) }
    val send by rememberUpdatedState(pointer)
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (paused)
            Button(onClick = { suspend_guest(false) }) { Text("Oturuma devam et") }
        else if (image == null || (!booted && !details))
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

        if (metrics.warning.isNotEmpty() && !paused)
            Surface(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp), shape = MaterialTheme.shapes.medium) {
                Text(metrics.warning, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.error)
            }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            val diameter = 48.dp
            val density = LocalDensity.current
            val end = with(density) { (maxWidth - diameter).toPx().coerceAtLeast(0f) }
            val bottom = with(density) { (maxHeight - diameter).toPx().coerceAtLeast(0f) }
            if (booted && image != null && !paused) {
                var guardian by remember(end, bottom) { mutableStateOf(Offset(0f, bottom * 0.35f)) }
                Surface(
                    onClick = scan, shape = CircleShape, color = Color(0xe6101c2b),
                    modifier = Modifier.offset { IntOffset(guardian.x.roundToInt(), guardian.y.roundToInt()) }.size(diameter).pointerInput(end, bottom) {
                        detectDragGestures { change, delta ->
                            change.consume()
                            guardian = Offset((guardian.x + delta.x).coerceIn(0f, end), (guardian.y + delta.y).coerceIn(0f, bottom))
                        }
                    }
                ) {
                    Image(painterResource(R.drawable.ic_frizguardian), "FrizGuardian aramasını aç", Modifier.padding(6.dp))
                }
            }
            var position by remember(end, bottom) { mutableStateOf(Offset(end, 0f)) }
            Box(Modifier.offset { IntOffset(position.x.roundToInt(), position.y.roundToInt()) }) {
                Surface(
                    onClick = { expanded = true },
                    shape = CircleShape,
                    color = Color(0xdd142739),
                    modifier = Modifier.size(diameter).pointerInput(end, bottom) {
                        detectDragGestures { change, delta ->
                            change.consume()
                            position = Offset((position.x + delta.x).coerceIn(0f, end), (position.y + delta.y).coerceIn(0f, bottom))
                        }
                    }
                ) {
                    Image(painterResource(R.drawable.ic_frizspace), "Sanal Android menüsü", Modifier.padding(7.dp).clip(CircleShape))
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.width(232.dp)) {
                    Text("FRIZSPACE    /    ${if (metrics.hardware) "KVM" else "TCG"}", Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    Text(metrics_summary(metrics), Modifier.padding(start = 16.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    if (!booted)
                        DropdownMenuItem(text = { Text(if (details) "Kuruluma dön" else "Açılış ayrıntıları") }, enabled = !paused,
                            onClick = { details = !details; display_boot(details); expanded = false })
                    DropdownMenuItem(text = { Text("FrizGuardian · Alan seç") }, enabled = image != null && booted && !paused, onClick = { expanded = false; scan() })
                    DropdownMenuItem(text = { Text(if (paused) "Devam et" else "Duraklat") }, onClick = { expanded = false; suspend_guest(!paused) })
                    DropdownMenuItem(text = { Text("Güç tuşu") }, enabled = !paused, onClick = { expanded = false; power() })
                    DropdownMenuItem(text = { Text("Tanılama") }, onClick = { expanded = false; diagnostics = true })
                    DropdownMenuItem(text = { Text("Yeniden başlat") }, onClick = { expanded = false; restart() })
                    DropdownMenuItem(text = { Text("Durdur", color = MaterialTheme.colorScheme.error) }, onClick = { expanded = false; stop() })
                }
            }
        }
    }

    if (diagnostics)
        diagnostic_dialog(metrics, thermal, status) { diagnostics = false }
}

private fun metrics_summary(metrics: metrics_t): String {
    val memory = metrics.memory_mib?.let { "$it MiB" } ?: "RAM —"
    val load = metrics.cpu_percent?.let { "CPU %$it" } ?: "CPU —"
    return "${metrics.frames} FPS · $load · $memory"
}

@Composable
private fun diagnostic_dialog(metrics: metrics_t, thermal: Int, status: String, dismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val report = listOf(
        "FrizSpace 2.0 · Android ${android.os.Build.VERSION.RELEASE}",
        status, metrics_summary(metrics),
        if (metrics.hardware) "KVM" else "TCG",
        if (metrics.streaming) "Kare aktarımı: bellek" else "Kare aktarımı: geçici dosya",
        "Zygote yeniden başlatma: ${metrics.restarts}",
        "Termal seviye: $thermal / 6",
        metrics.warning
    ).filter(String::isNotBlank).joinToString("\n")
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Oturum raporu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(report)
                Text("FPS, alınan farklı kareleri gösterir. CPU birden fazla çekirdekte %100’ü aşabilir. Çizgi, ölçümün alınamadığını belirtir.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { clipboard.setText(AnnotatedString(report)); dismiss() }) { Text("Raporu kopyala") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Kapat") } }
    )
}
