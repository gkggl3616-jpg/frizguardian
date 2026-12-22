package app.friz.guardian.scanner

import java.nio.ByteBuffer
import java.nio.ByteOrder
import app.friz.guardian.R

enum class value_type(val label: String, val bytes: Int, val explanation: Int) {
    byte("BYTE", 1, R.string.help_byte),
    word("WORD", 2, R.string.help_word),
    dword("DWORD", 4, R.string.help_dword),
    qword("QWORD", 8, R.string.help_qword),
    float("FLOAT", 4, R.string.help_float),
    double("DOUBLE", 8, R.string.help_double);

    fun encode(input: String): ByteArray? {
        val value = input.trim()
        val buffer = ByteBuffer.allocate(bytes).order(ByteOrder.LITTLE_ENDIAN)

        when (this) {
            byte -> {
                val integer = value.toLongOrNull()?.takeIf { it in Byte.MIN_VALUE.toLong()..UByte.MAX_VALUE.toLong() } ?: return null
                buffer.put(integer.toByte())
            }
            word -> {
                val integer = value.toLongOrNull()?.takeIf { it in Short.MIN_VALUE.toLong()..UShort.MAX_VALUE.toLong() } ?: return null
                buffer.putShort(integer.toShort())
            }
            dword -> {
                val integer = value.toLongOrNull()?.takeIf { it in Int.MIN_VALUE.toLong()..UInt.MAX_VALUE.toLong() } ?: return null
                buffer.putInt(integer.toInt())
            }
            qword -> {
                val integer = value.toLongOrNull()?.toULong() ?: value.toULongOrNull() ?: return null
                buffer.putLong(integer.toLong())
            }
            float -> {
                val number = value.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
                buffer.putFloat(number)
            }
            double -> {
                val number = value.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
                buffer.putDouble(number)
            }
        }

        return buffer.array()
    }
}
