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

    fun readings(result: ocr_result_t): List<reading_t> {
        val labels = mutableMapOf<String, MutableSet<String>>()
        val sources = mutableMapOf<String, String>()
        for (line in result.recognized_text.flatMap { it.lines() }.distinct()) {
            val values = c_numeric_text.candidates(listOf(line))
            for (candidate in values)
                sources.putIfAbsent(candidate.value, line)
            val value = values.singleOrNull() ?: continue
            val names = categories.filterValues { it.containsMatchIn(line) }.keys
            labels.getOrPut(value.value) { mutableSetOf() }.addAll(names)
        }

        return result.candidates.sortedByDescending { it.agreement }.map { candidate ->
            val label = labels[candidate.value]?.singleOrNull() ?: "Belirsiz"
            reading_t(label, candidate.value, candidate.approximate, candidate.agreement, sources[candidate.value].orEmpty())
        }
    }
}
