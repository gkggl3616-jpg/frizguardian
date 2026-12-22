package app.friz.space.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.friz.guardian.scanner.value_type
import app.friz.space.ui.c_guardian_colors as ink

@Composable
private fun reading_details(item: reading_t, dismiss: () -> Unit) {
    val types = value_type.entries.filter { it.encode(item.value) != null }.joinToString { it.label }
    val body = buildString {
        appendLine("Okunan satır")
        appendLine(item.source.ifBlank { item.formatted })
        appendLine()
        appendLine("${item.agreement} / 3 okuma aynı sonucu verdi. Uyum %${item.percent}.")
        if (item.approximate)
            appendLine("Bu sayı kısaltmadan hesaplandı. Tam değer aramasına girmez.")
        appendLine()
        appendLine("Uyumlu sayı biçimleri")
        appendLine(types.ifEmpty { "Uygun biçim bulunamadı." })
        appendLine()
        append("Etiket satırdaki sözcüklerden tahmin edilir. Görüntü, oyunun kullandığı gerçek veri türünü göstermez.")
    }
    guardian_help("${item.label}   ${item.formatted}", body, dismiss)
}

@Composable
private fun reading_row(item: reading_t, index: Int, selected: Boolean, saved: Boolean, select: () -> Unit, inspect: () -> Unit, bookmark: () -> Unit) {
    val background = when {
        selected -> ink.active
        index % 2 == 0 -> Color(0x70213142)
        else -> Color.Transparent
    }
    val tone = if (item.agreement == 3) ink.accent else ink.amber
    Row(Modifier.fillMaxWidth().background(background).heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).semantics { contentDescription = if (selected) "Seçimi bırak ${item.formatted}" else "Seç ${item.formatted}" }
            .clickable(role = Role.Checkbox, onClick = select), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(4.dp)
            Box(Modifier.size(19.dp).background(if (selected) ink.accent else ink.well, shape)
                .border(1.dp, if (selected) ink.accent else ink.muted, shape), contentAlignment = Alignment.Center) {
                if (selected)
                    glyph(tool_t.check, ink.well, 16.dp)
            }
        }
        Row(Modifier.weight(1f).clickable(onClick = inspect).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.formatted, fontSize = 19.sp, lineHeight = 22.sp, color = ink.text, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.label, color = ink.muted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("%${item.percent}", color = tone, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(top = 4.dp)) {
                    repeat(3) {
                        Spacer(Modifier.width(12.dp).height(4.dp).background(if (it < item.agreement) tone else ink.rule, RoundedCornerShape(1.dp)))
                    }
                }
            }
        }
        tool(if (saved) tool_t.saved else tool_t.save, if (saved) "Kaydı kaldır ${item.formatted}" else "Kaydet ${item.formatted}",
            if (saved) ink.accent else ink.muted, 44.dp, bookmark)
    }
}

@Composable
internal fun ColumnScope.guardian_results(session: c_scan_session, matches: List<reading_t>, saved_tab: Boolean, status: String, select_tab: (Boolean) -> Unit, search: () -> Unit) {
    var sort by remember { mutableIntStateOf(0) }
    var selected by remember(saved_tab, session.search) { mutableStateOf(emptySet<String>()) }
    var details by remember { mutableStateOf<reading_t?>(null) }
    val items = if (saved_tab) session.saved.toList() else matches
    val rows = remember(items, sort) {
        when (sort) {
            1 -> items.sortedByDescending { it.number }
            2 -> items.sortedBy { it.number }
            else -> items.sortedByDescending { it.agreement }
        }
    }
    val marked = rows.filter { it.key in selected }
    LaunchedEffect(rows) {
        if (marked.size != selected.size)
            selected = marked.map { it.key }.toSet()
    }
    val order = when (sort) {
        1 -> "Büyükten küçüğe"
        2 -> "Küçükten büyüğe"
        else -> "Okuma uyumu"
    }
    Row(Modifier.fillMaxWidth().background(ink.well).height(42.dp), verticalAlignment = Alignment.CenterVertically) {
        tool(tool_t.search, "Değer ara", ink.accent, 44.dp, search)
        for (saved in listOf(false, true)) {
            val active = saved_tab == saved
            val color = if (active) ink.accent else ink.muted
            val count = if (saved) session.saved.size else matches.size
            val title = if (saved) "Kayıt" else "Sonuç"
            Box(Modifier.fillMaxHeight().weight(1f).clickable(role = Role.Tab) { select_tab(saved) }) {
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    glyph(if (saved) tool_t.save else tool_t.results, color, 17.dp)
                    Text("$title · $count", fontWeight = FontWeight.SemiBold, color = color, fontSize = 14.sp, maxLines = 1)
                }
                if (active)
                    Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(ink.accent))
            }
        }
    }
    Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rows.isNotEmpty())
            tool(tool_t.all, "Tümünü seç veya bırak", if (marked.isEmpty()) ink.muted else ink.accent, 44.dp) {
                selected = if (marked.size == rows.size) emptySet() else rows.map { it.key }.toSet()
            }
        else
            Spacer(Modifier.width(12.dp))
        if (marked.isEmpty()) {
            Text(if (saved_tab) "Oturum kayıtları" else session.search.title, Modifier.weight(1f), color = ink.text,
                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(order, color = ink.muted, fontSize = 12.sp)
            tool(tool_t.sort, "Sıralamayı değiştir", ink.accent) { sort = (sort + 1) % 3 }
        } else {
            Text("${marked.size} seçili", Modifier.weight(1f), color = ink.accent, fontSize = 14.sp)
            Row(Modifier.clip(RoundedCornerShape(5.dp)).background(ink.tile).clickable {
                if (saved_tab) session.saved.removeAll(marked.toSet()) else session.save(marked)
                selected = emptySet()
            }.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                glyph(if (saved_tab) tool_t.trash else tool_t.save, ink.accent, 16.dp)
                Text(if (saved_tab) "Kaldır" else "Kaydet", Modifier.padding(start = 6.dp), fontSize = 13.sp, color = ink.accent)
            }
            tool(tool_t.close, "Seçimi temizle", ink.muted) { selected = emptySet() }
        }
    }
    HorizontalDivider(color = ink.rule)
    if (rows.isEmpty()) {
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (saved_tab) "Henüz kayıt yok" else status, color = ink.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(if (saved_tab) "Bir satırın sağındaki yer imine dokun." else "Değeri ve yanındaki etiketi birlikte seç.",
                color = ink.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    } else {
        LazyColumn(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(max = 314.dp)) {
            itemsIndexed(rows, key = { _, item -> item.key }) { index, item ->
                val saved = session.saved.any { it.key == item.key }
                reading_row(item, index, item.key in selected, saved,
                    select = { selected = if (item.key in selected) selected - item.key else selected + item.key },
                    inspect = { details = item },
                    bookmark = { if (saved) session.saved.removeAll { it.key == item.key } else session.save(listOf(item)) })
                HorizontalDivider(color = ink.rule.copy(alpha = 0.48f))
            }
        }
    }
    Row(Modifier.fillMaxWidth().background(ink.well).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (saved_tab) "Oturum bitince silinir" else "${session.search.type?.label ?: "Otomatik"}   ·   En az %${session.search.threshold}",
            Modifier.weight(1f), fontSize = 12.sp, color = ink.muted)
        Text("Yeni arama", Modifier.clickable(onClick = search).padding(vertical = 4.dp), fontSize = 13.sp, color = ink.accent, fontWeight = FontWeight.Bold)
    }
    details?.let { reading_details(it) { details = null } }
}
