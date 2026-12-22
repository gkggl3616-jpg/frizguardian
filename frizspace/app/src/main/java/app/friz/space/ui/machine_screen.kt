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
    val depth = listOf(Color(0xff122b3d), Color(0xff0b1424), Color(0xff050810))
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.radialGradient(depth)), contentAlignment = Alignment.Center) {
        val diameter = minOf(maxWidth * 0.56f, maxHeight * 0.39f, 232.dp)
        val compact = maxHeight < 500.dp
        Column(Modifier.safeDrawingPadding().padding(horizontal = 26.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2
                    val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                    val glow = Brush.radialGradient(listOf(accent.copy(alpha = 0.20f), Color.Transparent), center, radius * 1.35f)
                    drawCircle(glow, radius * 1.35f)
                    star_flight(center, radius * 0.54f, 0.86f)
                    drawCircle(accent.copy(alpha = 0.10f), radius, style = stroke)
                    drawCircle(accent.copy(alpha = 0.24f), radius * 0.8f, style = Stroke(1.dp.toPx()))
                    val sweep = if (progress == null) 96f else 360f * progress / 100f
                    val start = if (progress == null) angle else -90f
                    drawArc(accent, start, sweep, false, style = stroke)
                    if (progress == null) {
                        drawArc(Color(0xff829aff), start + 180f, 42f, false, style = stroke)
                        rotate(angle + sweep) { drawCircle(Color.White, 2.dp.toPx(), Offset(size.width, center.y)) }
                    }
                }
                Image(painterResource(R.drawable.ic_frizspace), "FrizSpace", Modifier.fillMaxSize(0.56f).clip(CircleShape))
            }
            Spacer(Modifier.height(if (compact) 8.dp else 26.dp))
            Text("FRIZSPACE", color = Color.White, fontSize = if (compact) 19.sp else 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 5.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(painterResource(R.drawable.ic_frizguardian), null, Modifier.size(24.dp).clip(CircleShape))
                Text("FrizGuardian", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(if (compact) 10.dp else 36.dp))
            if (progress != null)
                Text("%$progress", color = accent, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(status, color = Color(0xffd6e6f6), fontSize = 16.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun machine_screen(image: Bitmap?, status: String, booted: Boolean, pointer: (Float, Float, Boolean) -> Unit, scan: () -> Unit, stop: () -> Unit, display_boot: (Boolean) -> Unit = {},
    paused: Boolean = false, suspend_guest: (Boolean) -> Unit = {}, restart: () -> Unit = {}, power: () -> Unit = {},
    metrics: metrics_t = metrics_t(), thermal: Int = 0, save: (() -> Unit)? = null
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
                    if (booted && image != null && save != null)
                        DropdownMenuItem(text = { Text("Kaydet ve kapat") }, onClick = { expanded = false; save() })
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
