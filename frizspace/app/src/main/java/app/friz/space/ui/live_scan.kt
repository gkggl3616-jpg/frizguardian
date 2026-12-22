package app.friz.space.ui

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.friz.guardian.ocr.c_screen_ocr
import app.friz.guardian.ocr.c_numeric_text
import app.friz.guardian.ocr.ocr_result_t
import kotlinx.coroutines.*
import kotlin.math.roundToInt

object c_live_results {
    private val categories = mapOf(
        "Altın" to "coins?|gold|altın|altin|para",
        "Elmas" to "gems?|diamonds?|elmas",
        "Deneyim" to "xp|exp|experience|deneyim",
        "Seviye" to "lv|lvl|level|seviye",
        "Can" to "hp|health|can",
        "Enerji" to "energy|enerji|stamina",
        "Mana" to "mana|mp",
        "Saldırı" to "attack|atk|saldırı|damage|hasar",
        "Savunma" to "defense|defence|def|savunma",
        "Kritik" to "crit|critical|kritik",
        "Mühimmat" to "ammo|mermi",
        "Skor" to "score|puan|skor"
    ).mapValues { Regex("\\b(${it.value})\\b", RegexOption.IGNORE_CASE) }

    fun matches(result: ocr_result_t, target: String, threshold: Int): List<String> {
        val labels = mutableMapOf<String, MutableSet<String>>()
        for (line in result.recognized_text.flatMap { it.lines() }) {
            val value = c_numeric_text.candidates(listOf(line)).singleOrNull() ?: continue
            val names = categories.filterValues { it.containsMatchIn(line) }.keys
            labels.getOrPut(value.value) { mutableSetOf() }.addAll(names)
        }

        return result.candidates.sortedByDescending { it.agreement }.mapNotNull { candidate ->
            if (target.isNotBlank() && (candidate.value != target.trim() || candidate.approximate))
                return@mapNotNull null

            val percent = candidate.agreement * 100 / 3
            if (percent < threshold)
                return@mapNotNull null

            val label = labels[candidate.value]?.singleOrNull() ?: "Belirsiz"
            val prefix = if (candidate.approximate) "≈" else ""
            "$label · $prefix${candidate.value} · %$percent"
        }
    }
}

@Composable
fun live_scan(image: Bitmap, close: () -> Unit) {
    val latest by rememberUpdatedState(image)
    var area by remember(image.width, image.height) { mutableStateOf<Rect?>(null) }
    var preview by remember(image.width, image.height) { mutableStateOf<Rect?>(null) }
    var target by remember { mutableStateOf("") }
    var threshold by remember { mutableIntStateOf(90) }
    var result by remember(area) { mutableStateOf<ocr_result_t?>(null) }
    var failed by remember(area) { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary

    LaunchedEffect(area, image.width, image.height) {
        val selection = area ?: return@LaunchedEffect
        val reader = c_screen_ocr()
        var previous: Bitmap? = null
        while (isActive) {
            val frame = latest
            if (frame !== previous) {
                try {
                    result = withContext(Dispatchers.Default) { reader.read(frame, selection) }
                    failed = false
                    previous = frame
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    failed = true
                    result = null
                }
            }
            delay(1000)
        }
    }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding().padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("FrizGuardian · Canlı")
                TextButton(onClick = close) { Text("Taramayı kapat") }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(image.asImageBitmap(), "Sanal ekranda alan seç", Modifier.aspectRatio(image.width.toFloat() / image.height)
                    .drawWithContent {
                        drawContent()
                        val bounds = preview ?: area ?: return@drawWithContent
                        val x = size.width / image.width
                        val y = size.height / image.height
                        drawRect(accent, Offset(bounds.left * x, bounds.top * y), Size(bounds.width() * x, bounds.height() * y), style = Stroke(2.dp.toPx()))
                    }
                    .pointerInput(image.width, image.height) {
                        var start = Offset.Zero
                        detectDragGestures(
                            onDragStart = { start = it; area = null; preview = null },
                            onDragCancel = { preview = null },
                            onDragEnd = {
                                area = preview?.takeIf { it.width() >= c_screen_ocr.minimum_region && it.height() >= c_screen_ocr.minimum_region }
                                preview = null
                            }
                        ) { change, _ ->
                            val end = change.position
                            val x = image.width.toFloat() / size.width
                            val y = image.height.toFloat() / size.height
                            val bounds = Rect((start.x * x).toInt(), (start.y * y).toInt(), (end.x * x).toInt(), (end.y * y).toInt())
                            bounds.sort()
                            if (bounds.intersect(0, 0, image.width, image.height))
                                preview = bounds
                        }
                    })
            }
            Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(target, { target = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tam değer · boşsa tümü") })
                Text("OCR uyumu ≥ %$threshold · 3 okuma", color = accent)
                Slider(threshold.toFloat(), { threshold = it.roundToInt() }, valueRange = 0f..100f)
                val reading = result
                when {
                    area == null -> Text("Sayı ve başlığının çevresini sürükleyerek seç.")
                    failed -> Text("Okuma başarısız. Yeniden deneniyor.")
                    reading == null -> Text("Okunuyor…")
                    else -> {
                        val matches = remember(reading, target, threshold) { c_live_results.matches(reading, target, threshold) }
                        Text(matches.joinToString("\n").ifEmpty { "Eşleşme yok" })
                    }
                }
            }
        }
    }
}
