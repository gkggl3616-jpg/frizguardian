package app.friz.guardian.ocr

import java.util.Locale

object c_numeric_text {
    private val tokens = Regex("""(?<![\p{L}\d])[-+−]?\d+(?:(?:[.,]\d+)|(?:[ \u00a0\u202f]\d{3}(?!\d)))*(?:[ \u00a0\u202f]?(?iu:milyon|milyar|trilyon|mlr|mn|bin|[kmbt])(?!\p{L}))?""")
    private val grouped = Regex("""\d{1,3}(?:[.,]\d{3})+""")
    private val suffix_powers = mapOf(
        "K" to listOf(3), "BIN" to listOf(3), "BİN" to listOf(3),
        "M" to listOf(6), "MN" to listOf(6), "MILYON" to listOf(6),
        "B" to listOf(3, 9), "MLR" to listOf(9), "MILYAR" to listOf(9),
        "T" to listOf(12), "TRILYON" to listOf(12)
    )

    fun candidates(texts: List<String>): List<numeric_candidate_t> {
        val agreement = mutableMapOf<Pair<String, Boolean>, Int>()

        for (text in texts) {
            val values = tokens.findAll(text)
                .flatMap { normalize(it.value).asSequence() }
                .toSet()

            for (value in values)
                agreement[value] = (agreement[value] ?: 0) + 1
        }

        return agreement.entries
            .map { numeric_candidate_t(it.key.first, it.value, it.key.second) }
            .sortedWith(compareByDescending<numeric_candidate_t> { it.agreement }.thenBy { it.approximate }.thenBy { it.value })
    }

    private fun normalize(raw: String): List<Pair<String, Boolean>> {
        val compact = raw.replace('−', '-').filterNot { it.isWhitespace() || it == '\u00a0' || it == '\u202f' }
        val suffix = compact.takeLastWhile(Char::isLetter)
        val magnitudes = suffix_powers[suffix.uppercase(Locale.ROOT).replace('İ', 'I')]
        val number = if (magnitudes != null) compact.dropLast(suffix.length) else compact
        val sign = if (number.startsWith('-')) "-" else ""
        val digits = number.removePrefix("-").removePrefix("+")

        if (digits.isEmpty() || digits.length > 80)
            return emptyList()

        val interpretations = mutableSetOf<String>()
        val periods = digits.count { it == '.' }
        val commas = digits.count { it == ',' }

        if (periods == 0 && commas == 0)
            interpretations.add(digits)

        if (grouped.matches(digits) && (periods == 0 || commas == 0))
            interpretations.add(digits.replace(".", "").replace(",", ""))

        if (periods + commas == 1)
            interpretations.add(digits.replace(',', '.'))

        if (periods > 0 && commas > 0) {
            val decimal_position = maxOf(digits.lastIndexOf('.'), digits.lastIndexOf(','))
            val integral = digits.substring(0, decimal_position)
            val fractional = digits.substring(decimal_position + 1)

            if (grouped.matches(integral) && fractional.all(Char::isDigit))
                interpretations.add(integral.replace(".", "").replace(",", "") + "." + fractional)
        }

        return interpretations.flatMap { interpretation ->
            val decimal = (sign + interpretation).toBigDecimalOrNull() ?: return@flatMap emptyList()

            if (magnitudes == null)
                listOf(decimal.stripTrailingZeros().toPlainString() to false)
            else
                magnitudes.map { decimal.scaleByPowerOfTen(it).stripTrailingZeros().toPlainString() to true }
        }.distinct()
    }
}
