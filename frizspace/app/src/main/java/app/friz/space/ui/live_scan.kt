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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import app.friz.space.R
import app.friz.guardian.ocr.ocr_result_t
import kotlinx.coroutines.*
import kotlin.math.roundToInt

class c_scan_session {
    var region by mutableStateOf<Rect?>(null)
    var target by mutableStateOf("")
    var threshold by mutableIntStateOf(90)
    val saved = mutableStateListOf<String>()
}

@Composable
fun live_scan(image: Bitmap, session: c_scan_session, close: () -> Unit) {
    val latest by rememberUpdatedState(image)
    var area by remember(image.width, image.height) {
        mutableStateOf(session.region?.takeIf { it.right <= image.width && it.bottom <= image.height })
    }
    var preview by remember(image.width, image.height) { mutableStateOf<Rect?>(null) }
    var selecting by remember { mutableStateOf(area == null) }
    var help by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var result by remember(area) { mutableStateOf<ocr_result_t?>(null) }
    var failed by remember(area) { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary

    BackHandler {
        if (selecting && area != null)
            selecting = false
        else
            close()
    }

    LaunchedEffect(area, image.width, image.height, selecting, tab) {
        if (selecting || tab == 2)
            return@LaunchedEffect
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
                            tab = 0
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

        val alignment = if ((area?.centerY() ?: 0) < image.height / 2) Alignment.BottomCenter else Alignment.TopCenter
        val matches = remember(result, session.target, session.threshold) {
            result?.let { c_live_results.matches(it, session.target, session.threshold) }.orEmpty()
        }
        Surface(
            modifier = Modifier.align(alignment).safeDrawingPadding().imePadding().padding(10.dp).widthIn(max = 530.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.large, color = Color(0xf5111b29), contentColor = Color(0xffedf5ff), shadowElevation = 12.dp
        ) {
            Column(Modifier.heightIn(max = 422.dp).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_frizguardian), null, Modifier.size(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("FrizGuardian", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    TextButton(onClick = { help = true }, modifier = Modifier.width(44.dp)) { Text("?") }
                    TextButton(onClick = close) { Text("Küçült") }
                }
                Row(Modifier.fillMaxWidth().background(Color(0xff192638))) {
                    val titles = listOf("Arama", "Sonuç · ${matches.size}", "Kayıt · ${session.saved.size}")
                    for ((index, title) in titles.withIndex())
                        Column(Modifier.weight(1f).clickable { tab = index }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, Modifier.padding(vertical = 12.dp), fontSize = 14.sp, color = if (tab == index) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.fillMaxWidth().height(2.dp).background(if (tab == index) accent else Color.Transparent))
                        }
                }

                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (tab == 0) {
                        OutlinedTextField(
                            session.target, { if (it.length <= 32 && it.all { char -> char.isDigit() || char in "+-.,−" }) session.target = it }, Modifier.fillMaxWidth(),
                            singleLine = true, label = { Text("Tam değer") }, placeholder = { Text("Boş bırakırsan tüm sayılar") },
                            trailingIcon = {
                                if (session.target.isNotEmpty())
                                    TextButton(onClick = { session.target = "" }) { Text("Sil") }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        Text("En düşük okuma uyumu    %${session.threshold}", color = accent, fontSize = 14.sp)
                        Slider(session.threshold.toFloat(), { session.threshold = it.roundToInt() }, valueRange = 0f..100f)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { selecting = true }, modifier = Modifier.weight(1f)) { Text("Alan seç") }
                            Button(onClick = { tab = 1 }, modifier = Modifier.weight(1f)) { Text("Ara") }
                        }
                    } else {
                        val saved = tab == 2
                        val rows = if (saved) session.saved else matches
                        val caption = when {
                            saved -> "Bu oturumda kaydedilen okumalar"
                            failed -> "Okuma başarısız. Yeniden deneniyor."
                            result == null -> "Bölge okunuyor…"
                            rows.isEmpty() -> "Eşleşme yok. Alanı veya eşiği değiştir."
                            else -> "Canlı okuma   ·   Yüksek uyumdan düşüğe"
                        }
                        Text(caption, color = accent, fontSize = 14.sp)
                        for (entry in rows) {
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry, Modifier.weight(1f), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                val exists = entry in session.saved
                                TextButton(onClick = { if (exists) session.saved.remove(entry) else session.saved.add(entry) }) {
                                    Text(if (exists) "Kaldır" else "Kaydet")
                                }
                            }
                        }
                        TextButton(onClick = { tab = 0 }) { Text("Aramaya dön") }
                    }
                }
            }
        }
    }
    if (help)
        AlertDialog(
            onDismissRequest = { help = false },
            title = { Text("Ekrandaki değeri bul") },
            text = { Text("Sayı ve yanındaki etiketi seç. Örneğin 91 yazarak yalnızca 91’i bulabilirsin. Eşik üç görüntü okumasının uyumudur. %100, üçünün de aynı sonucu verdiğini söyler. Doğruluk garantisi vermez. ≈ kısaltılmış sayıları gösterir. Kayıtlar oturum kapanınca silinir.") },
            confirmButton = { TextButton(onClick = { help = false }) { Text("Anladım") } }
        )
}
