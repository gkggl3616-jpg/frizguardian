package app.friz.guardian

import app.friz.guardian.ocr.c_numeric_text
import app.friz.guardian.scanner.value_type
import org.junit.Assert.*
import org.junit.Test

class c_numeric_text_test {
    @Test
    fun localized_numbers_and_agreement() {
        val readings = listOf("Para 1.234,50", "Para 1,234.50", "Para 1234.50")
        val candidates = c_numeric_text.candidates(readings)

        assertEquals("1234.5", candidates.first().value)
        assertEquals(3, candidates.first().agreement)
        assertFalse(candidates.first().approximate)
    }

    @Test
    fun ambiguous_grouping_is_not_guessed() {
        val candidates = c_numeric_text.candidates(listOf("1,234"))
        assertEquals(setOf("1.234", "1234"), candidates.map { it.value }.toSet())
    }

    @Test
    fun abbreviated_values_are_marked_approximate() {
        val candidates = c_numeric_text.candidates(listOf("1.5K", "1,5K"))

        assertEquals("1500", candidates.first().value)
        assertEquals(2, candidates.first().agreement)
        assertTrue(candidates.first().approximate)
    }

    @Test
    fun byte_patterns_support_signed_and_unsigned_values() {
        assertArrayEquals(byteArrayOf(-1), value_type.byte.encode("255"))
        assertArrayEquals(value_type.byte.encode("-1"), value_type.byte.encode("255"))
        assertNull(value_type.byte.encode("256"))
        assertArrayEquals(byteArrayOf(0x34, 0x12), value_type.word.encode("4660"))
        assertArrayEquals(byteArrayOf(-1, -1, -1, -1), value_type.dword.encode("4294967295"))
        assertArrayEquals(ByteArray(8) { -1 }, value_type.qword.encode("18446744073709551615"))
        assertNull(value_type.qword.encode("18446744073709551616"))
    }

    @Test
    fun decimal_values_use_little_endian_ieee754() {
        assertArrayEquals(byteArrayOf(0, 0, 0x80.toByte(), 0x3f), value_type.float.encode("1,0"))
        assertArrayEquals(byteArrayOf(0, 0, 0, 0, 0, 0, 0xf0.toByte(), 0x3f), value_type.double.encode("1.0"))
        assertNull(value_type.float.encode("Infinity"))
    }
}
