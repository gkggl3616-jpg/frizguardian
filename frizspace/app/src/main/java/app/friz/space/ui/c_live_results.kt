package app.friz.space.ui

import app.friz.guardian.ocr.c_numeric_text
import app.friz.guardian.ocr.ocr_result_t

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
        "Kalkan" to "shield|kalkan|armor|zırh",
        "Dayanıklılık" to "durability|dayanıklılık",
        "Hız" to "speed|hız|hiz",
        "Puan" to "points?|pts",
        "Yakıt" to "fuel|yakıt",
        "Anahtar" to "keys?|anahtar",
        "Skor" to "score|puan|skor"
    ).mapValues { Regex("\\b(${it.value})\\b", RegexOption.IGNORE_CASE) }

    fun matches(result: ocr_result_t, target: String, threshold: Int): List<String> {
        val entered = target.trim().replace(',', '.').replace('−', '-')
        val number = entered.toBigDecimalOrNull()
        if (target.isNotBlank() && number == null)
            return emptyList()
        val labels = mutableMapOf<String, MutableSet<String>>()
        for (line in result.recognized_text.flatMap { it.lines() }) {
            val value = c_numeric_text.candidates(listOf(line)).singleOrNull() ?: continue
            val names = categories.filterValues { it.containsMatchIn(line) }.keys
            labels.getOrPut(value.value) { mutableSetOf() }.addAll(names)
        }

        return result.candidates.sortedByDescending { it.agreement }.mapNotNull { candidate ->
            if (number != null && (candidate.approximate || candidate.value.toBigDecimalOrNull()?.compareTo(number) != 0))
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
