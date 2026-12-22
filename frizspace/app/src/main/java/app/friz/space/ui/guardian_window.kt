package app.friz.space.ui

import android.graphics.Rect
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.friz.space.R
import app.friz.space.ui.c_guardian_colors as ink
import kotlin.math.roundToInt

@Composable
internal fun guardian_window(
    region: Rect, bottom: Boolean, searching: Boolean, paused: Boolean, practice: Boolean,
    select: () -> Unit, pause: () -> Unit, close: () -> Unit, files: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit
) {
    var help by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        var frame by remember { mutableStateOf(IntSize.Zero) }
        var position by remember(width, height, region) { mutableStateOf<Offset?>(null) }
        val limit_x = (width - frame.width).coerceAtLeast(0).toFloat()
        val limit_y = (height - frame.height).coerceAtLeast(0).toFloat()
        val origin = position ?: Offset(limit_x / 2, if (bottom) limit_y else 0f)
        val location = Offset(origin.x.coerceIn(0f, limit_x), origin.y.coerceIn(0f, limit_y))
        val shape = RoundedCornerShape(10.dp)
        val show_grip = maxWidth >= 390.dp
        val minimum = if (maxWidth < 355.dp) 35.dp else 40.dp
        val source = when {
            practice -> "Alıştırma"
            paused -> "Duraklatıldı"
            else -> "Canlı"
        }

        Column(Modifier.offset { IntOffset(location.x.roundToInt(), location.y.roundToInt()) }
            .widthIn(max = if (maxWidth >= 560.dp) 690.dp else 448.dp).fillMaxWidth().onSizeChanged { frame = it }
            .shadow(16.dp, shape).clip(shape).background(ink.panel).border(1.dp, ink.rule, shape)) {
            Row(Modifier.fillMaxWidth().background(ink.header).height(54.dp).padding(start = 8.dp, end = 3.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).fillMaxHeight().pointerInput(width, height, frame) {
                    detectDragGestures { change, distance ->
                        change.consume()
                        val current = position ?: Offset(limit_x / 2, if (bottom) limit_y else 0f)
                        position = Offset((current.x + distance.x).coerceIn(0f, limit_x), (current.y + distance.y).coerceIn(0f, limit_y))
                    }
                }, verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_frizguardian), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.weight(1f).padding(start = 7.dp)) {
                        Text(if (searching) "Değer ara" else "FrizGuardian", color = ink.text, fontSize = 15.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$source · ${region.width()}×${region.height()}", color = ink.accent, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 1)
                    }
                    if (show_grip)
                        glyph(tool_t.grip, ink.muted, 16.dp)
                }

                if (files != null)
                    tool(tool_t.file, "Dosya tarayıcısı", ink.muted, minimum, files)
                if (!practice)
                    tool(if (paused) tool_t.play else tool_t.pause, if (paused) "Okumayı sürdür" else "Okumayı duraklat", ink.accent, minimum, pause)
                tool(tool_t.area, "Alan seç", ink.text, minimum, select)
                tool(tool_t.help, "FrizGuardian yardımı", ink.text, minimum) { help = true }
                tool(if (practice) tool_t.close else tool_t.minimize, if (practice) "Alıştırmayı kapat" else "Küçült", ink.text, minimum, close)
            }
            content()
        }
    }

    if (help)
        guardian_help("FrizGuardian", "Üst çubuğu sürükleyerek pencereyi taşı. Çerçeve simgesiyle sayı ve etiketini birlikte seç.\n\nBüyüteçle değeri gir. Boş arama tüm sayıları listeler. Karşılaştırma işareti filtreyi, tür ise sayının hangi biçime sığması gerektiğini belirler.\n\n%100 üç okumanın da aynı sonuca ulaştığını gösterir. %66 iki, %33 tek okumadır. Uyum doğruluk garantisi vermez.\n\nAyrıntılar için değere, kaydetmek için yer imine dokun. Soldaki kutularla toplu seçim yapabilirsin. Kayıtlar ve geçmiş yalnızca bu oturumda tutulur.") { help = false }
}
