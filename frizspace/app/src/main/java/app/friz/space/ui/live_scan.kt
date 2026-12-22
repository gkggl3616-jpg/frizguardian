package app.friz.space.ui

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

@Composable
fun live_scan(image: Bitmap, session: c_scan_session, files: (() -> Unit)? = null, close: () -> Unit) {
    val latest by rememberUpdatedState(image)
    val practice = files != null
    var area by remember(image.width, image.height) {
        mutableStateOf(session.region?.takeIf { it.right <= image.width && it.bottom <= image.height })
    }
    var preview by remember(image.width, image.height) { mutableStateOf<Rect?>(null) }
    var selecting by remember(image.width, image.height) { mutableStateOf(area == null) }
    var searching by remember { mutableStateOf(false) }
    var saved_tab by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var readings by remember(area) { mutableStateOf<List<reading_t>?>(null) }
    var failed by remember(area) { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary

    BackHandler {
        when {
            selecting && area != null -> selecting = false
            searching -> searching = false
            saved_tab -> saved_tab = false
            else -> close()
        }
    }

    LaunchedEffect(area, image.width, image.height, selecting, saved_tab, paused) {
        if (selecting || saved_tab || paused)
            return@LaunchedEffect
        val selection = area ?: return@LaunchedEffect
        val reader = c_screen_ocr()
        var previous: Bitmap? = null
        while (isActive) {
            val frame = latest
            if (frame !== previous) {
                try {
                    readings = withContext(Dispatchers.Default) { c_live_results.readings(reader.read(frame, selection)) }
                    failed = false
                    previous = frame
                    if (practice)
                        break
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    failed = true
                    readings = null
                }
            }
            delay(1000)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Image(image.asImageBitmap(), "Sanal ekranda alan seç", Modifier.aspectRatio(image.width.toFloat() / image.height)
            .drawWithContent {
                drawContent()
                val bounds = preview ?: area?.takeUnless { selecting } ?: return@drawWithContent
                val x = size.width / image.width
                val y = size.height / image.height
                drawRect(accent, Offset(bounds.left * x, bounds.top * y), Size(bounds.width() * x, bounds.height() * y), style = Stroke(2.dp.toPx()))
            }
            .pointerInput(image.width, image.height, selecting) {
                if (!selecting)
                    return@pointerInput
                var start = Offset.Zero
                detectDragGestures(
                    onDragStart = { start = it; preview = null },
                    onDragCancel = { preview = null },
                    onDragEnd = {
                        preview?.takeIf { it.width() >= c_screen_ocr.minimum_region && it.height() >= c_screen_ocr.minimum_region }?.let {
                            area = it
                            session.region = it
                            selecting = false
                            saved_tab = false
                            paused = false
                            searching = true
                        }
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

        if (selecting) {
            Surface(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp), color = Color(0xee101c2b), contentColor = Color.White, shape = MaterialTheme.shapes.large) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sayıyı ve adını çerçevele", Modifier.weight(1f), fontSize = 14.sp)
                    TextButton(onClick = { if (area != null) selecting = false else close() }) { Text("Vazgeç") }
                }
            }
            return@Box
        }

        val bounds = area ?: return@Box
        val matches = remember(readings, session.search) { readings.orEmpty().filter(session.search::accepts) }
        val status = when {
            paused && readings == null -> "Okuma duraklatıldı"
            failed -> "Okunamadı. Yeniden deneniyor…"
            readings == null -> "Bölge okunuyor…"
            readings.isNullOrEmpty() -> "Bölgede sayı bulunamadı"
            else -> "Filtreye uyan değer yok"
        }
        guardian_window(bounds, bounds.centerY() < image.height / 2, searching, paused, practice,
            select = { selecting = true }, pause = { paused = !paused }, close = close, files = files) {
            if (searching)
                guardian_search(session, session.search, { searching = false }) {
                    session.apply_search(it)
                    saved_tab = false
                    searching = false
                }
            else
                guardian_results(session, matches, saved_tab, status, { saved_tab = it }) { searching = true }
        }
    }
}
