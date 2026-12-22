package app.friz.space.ui

import android.graphics.Rect
import androidx.compose.runtime.*
import app.friz.guardian.scanner.value_type
import java.math.BigDecimal

enum class comparison_t(val sign: String, val title: String) {
    equal("=", "Eşit"),
    different("≠", "Farklı"),
    greater(">", "Büyük"),
    smaller("<", "Küçük"),
    at_least("≥", "En az"),
    at_most("≤", "En çok");

    fun accepts(order: Int) = when (this) {
        equal -> order == 0
        different -> order != 0
        greater -> order > 0
        smaller -> order < 0
        at_least -> order >= 0
        at_most -> order <= 0
    }
}

data class search_t(
    val input: String = "",
    val comparison: comparison_t = comparison_t.equal,
    val type: value_type? = null,
    val threshold: Int = 90
) {
    val number = input.replace(',', '.').toBigDecimalOrNull()
    val valid = input.isEmpty() || number != null
    val title = if (input.isEmpty()) "Tüm sayılar" else "${comparison.sign} $input"

    fun press(key: String): search_t {
        val next = when (key) {
            "Sil" -> input.dropLast(1)
            "C" -> ""
            "±" -> if (input.startsWith('-')) input.drop(1) else "-$input"
            "," -> when {
                ',' in input -> input
                input.isEmpty() -> "0,"
                input == "-" -> "-0,"
                else -> "$input,"
            }
            else -> input + key
        }
        return if (next.length > 32) this else copy(input = next)
    }

    fun accepts(item: reading_t): Boolean {
        if (!valid || item.percent < threshold)
            return false
        if (number != null && (item.approximate || !comparison.accepts(item.number.compareTo(number))))
            return false
        return type == null || type.encode(item.value) != null
    }
}

data class reading_t(val label: String, val value: String, val approximate: Boolean, val agreement: Int, val source: String) {
    val number: BigDecimal = value.toBigDecimal()
    val percent = agreement * 100 / 3
    val formatted = if (approximate) "≈$value" else value
    val key = "$label/$formatted"
}

class c_scan_session {
    var region by mutableStateOf<Rect?>(null)
    var search by mutableStateOf(search_t())
    val history = mutableStateListOf<search_t>()
    val saved = mutableStateListOf<reading_t>()

    fun apply_search(query: search_t) {
        if (!query.valid)
            return
        search = query
        history.remove(query)
        history.add(0, query)
        if (history.size > 10)
            history.removeAt(history.lastIndex)
    }

    fun save(items: List<reading_t>) {
        for (item in items)
            if (saved.none { it.key == item.key })
                saved.add(item)
    }
}
