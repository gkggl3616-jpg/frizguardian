package app.friz.space.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.friz.guardian.scanner.value_type
import app.friz.space.ui.c_guardian_colors as ink

private val keypad = listOf(
    listOf("7", "8", "9", "Sil"),
    listOf("4", "5", "6", "C"),
    listOf("1", "2", "3", "±"),
    listOf(",", "0", "00", "Geçmiş")
)

@Composable
internal fun guardian_help(title: String, body: String, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        shape = RoundedCornerShape(12.dp),
        containerColor = ink.well,
        title = { Text(title, fontSize = 19.sp, color = ink.accent) },
        text = { Text(body, Modifier.verticalScroll(rememberScrollState()), color = ink.text, fontSize = 15.sp, lineHeight = 22.sp) },
        confirmButton = { TextButton(onClick = dismiss) { Text("Kapat") } }
    )
}

@Composable
private fun number_pad(history: List<search_t>, input: (String) -> Unit, restore: (search_t) -> Unit) {
    var history_open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in keypad)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (key in row) {
                    val operator = key == row.last()
                    val tone = if (operator) ink.accent else ink.text
                    val label = if (key == "C") "Temizle" else key
                    Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (operator) ink.active else ink.tile)
                        .semantics { contentDescription = "Tuş $label" }
                        .clickable(role = Role.Button) { if (key == "Geçmiş") history_open = true else input(key) },
                        contentAlignment = Alignment.Center) {
                        when (key) {
                            "Sil" -> glyph(tool_t.erase, tone)
                            "Geçmiş" -> glyph(tool_t.history, tone)
                            else -> Text(key, fontSize = 20.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace, color = tone)
                        }
                    }
                }
            }
    }
    if (history_open)
        AlertDialog(
            onDismissRequest = { history_open = false },
            title = { Text("Son aramalar") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (history.isEmpty())
                        Text("Bu oturumda henüz arama yapmadın.")
                    for (query in history)
                        Text("${query.title}   ·   ${query.type?.label ?: "Otomatik"}   ·   %${query.threshold}",
                            Modifier.fillMaxWidth().clickable { restore(query); history_open = false }.padding(vertical = 14.dp))
                }
            },
            confirmButton = { TextButton(onClick = { history_open = false }) { Text("Kapat") } }
        )
}

@Composable
private fun search_fields(query: search_t, change: (search_t) -> Unit) {
    var types_open by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf<value_type?>(null) }
    var type_guide by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(query.input, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Row(Modifier.fillMaxWidth().height(50.dp).background(ink.well, RoundedCornerShape(6.dp))
        .border(1.dp, if (query.valid) ink.accent else ink.amber, RoundedCornerShape(6.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(query.comparison.sign, color = ink.accent, fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        if (query.input.isEmpty())
            Text("Tüm değerler", Modifier.weight(1f), color = ink.muted, fontSize = 17.sp)
        else
            Text(query.input, Modifier.weight(1f).horizontalScroll(scroll), color = ink.text, fontSize = 23.sp,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(if (query.valid) "Değer" else "Eksik", Modifier.padding(start = 6.dp), fontSize = 12.sp, color = if (query.valid) ink.muted else ink.amber)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (option in comparison_t.entries) {
            val active = option == query.comparison
            Box(Modifier.weight(1f).height(37.dp).clip(RoundedCornerShape(5.dp)).background(if (active) ink.accent else ink.tile)
                .semantics { contentDescription = option.title }.clickable(role = Role.Button) { change(query.copy(comparison = option)) },
                contentAlignment = Alignment.Center) {
                Text(option.sign, color = if (active) ink.well else ink.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Tür filtresi", color = ink.muted, fontSize = 13.sp)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(6.dp)).background(ink.tile)
                .clickable { types_open = true }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(query.type?.label ?: "Otomatik", Modifier.weight(1f), color = ink.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                glyph(tool_t.down, ink.accent, 18.dp)
            }
            DropdownMenu(expanded = types_open, onDismissRequest = { types_open = false }, containerColor = ink.well) {
                DropdownMenuItem(text = { Text("Otomatik") }, onClick = { change(query.copy(type = null)); types_open = false })
                for (type in value_type.entries)
                    DropdownMenuItem(
                        text = { Text("${type.label}   ·   ${type.bytes} bayt") },
                        trailingIcon = { tool(tool_t.help, "${type.label} hakkında bilgi", ink.accent) { help = type } },
                        onClick = { change(query.copy(type = type)); types_open = false }
                    )
            }
        }
        tool(tool_t.help, "Tür filtresini açıkla", ink.accent) {
            if (query.type == null) type_guide = true else help = query.type
        }
    }

    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("En az uyum", color = ink.muted, fontSize = 13.sp)
        Slider(query.threshold.toFloat(), { change(query.copy(threshold = it.toInt())) }, Modifier.weight(1f).padding(horizontal = 6.dp),
            valueRange = 0f..100f, colors = SliderDefaults.colors(thumbColor = ink.accent, activeTrackColor = ink.accent, inactiveTrackColor = ink.rule))
        Text("%${query.threshold}", color = ink.accent, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
    }

    val guide = "Ekrandaki sayının seçtiğin biçimde yazılıp yazılamadığını denetler. Oyunun kullandığı veri türü görüntüden belirlenemez."
    if (type_guide)
        guardian_help("Otomatik", "Tüm sayı biçimleri kabul edilir. BYTE, DWORD ve FLOAT gibi adlar birer veri türüdür. Tür menüsündeki soru işaretleri örnekleri gösterir.\n\n$guide") { type_guide = false }
    help?.let { type ->
        guardian_help(type.label, stringResource(type.explanation) + "\n\n" + guide) { help = null }
    }
}

@Composable
internal fun guardian_search(session: c_scan_session, initial: search_t, cancel: () -> Unit, submit: (search_t) -> Unit) {
    var query by remember(initial) { mutableStateOf(initial) }
    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())) {
            val fields = @Composable { search_fields(query) { query = it } }
            val pad = @Composable { number_pad(session.history, { query = query.press(it) }, { query = it }) }
            if (maxWidth >= 520.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1.1f)) { fields() }
                    Column(Modifier.weight(1f)) { pad() }
                }
            else
                Column { fields(); pad() }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            action_key("Vazgeç", Modifier.weight(1f), action = cancel)
            action_key(if (query.input.isEmpty()) "Tümünü ara" else "Ara", Modifier.weight(1.55f), true, query.valid) { submit(query) }
        }
    }
}
