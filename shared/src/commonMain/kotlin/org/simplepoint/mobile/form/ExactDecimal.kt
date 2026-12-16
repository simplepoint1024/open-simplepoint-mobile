package org.simplepoint.mobile.form

/**
 * Pure-Kotlin lossless arbitrary-precision decimal for form condition comparisons, numeric range
 * bounds, and detail-table summations without IEEE-754 floating-point drift.
 */
@ConsistentCopyVisibility
data class ExactDecimal private constructor(
    val negative: Boolean,
    val digits: String,
    val scale: Int
) : Comparable<ExactDecimal> {

    val isZero: Boolean get() = digits == "0"

    override fun compareTo(other: ExactDecimal): Int {
        if (this.isZero && other.isZero) return 0
        if (this.negative != other.negative) return if (this.negative) -1 else 1
        val cmpMag = compareMagnitude(this, other)
        return if (this.negative) -cmpMag else cmpMag
    }

    operator fun plus(other: ExactDecimal): ExactDecimal {
        if (this.isZero) return other
        if (other.isZero) return this
        val targetScale = maxOf(this.scale, other.scale)
        val a = this.scaledDigits(targetScale)
        val b = other.scaledDigits(targetScale)
        return if (this.negative == other.negative) {
            normalize(this.negative, addUnsigned(a, b), targetScale)
        } else {
            val cmp = compareUnsigned(a, b)
            when {
                cmp == 0 -> ZERO
                cmp > 0 -> normalize(this.negative, subtractUnsigned(a, b), targetScale)
                else -> normalize(other.negative, subtractUnsigned(b, a), targetScale)
            }
        }
    }

    override fun toString(): String {
        if (isZero) return "0"
        val sign = if (negative) "-" else ""
        if (scale == 0) return "$sign$digits"
        val padded = digits.padStart(scale + 1, '0')
        val split = padded.length - scale
        return "$sign${padded.substring(0, split)}.${padded.substring(split)}"
    }

    private fun scaledDigits(targetScale: Int): String =
        if (targetScale <= scale) digits else digits + "0".repeat(targetScale - scale)

    companion object {
        val ZERO = ExactDecimal(false, "0", 0)
        private val DECIMAL_REGEX = Regex("""^[+-]?(\d+(\.\d*)?|\.\d+)$""")

        fun parseOrNull(raw: String?): ExactDecimal? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || !DECIMAL_REGEX.matches(trimmed)) return null
            val neg = trimmed.startsWith("-")
            val unsigned = trimmed.removePrefix("-").removePrefix("+")
            val dot = unsigned.indexOf('.')
            val rawDigits: String
            val rawScale: Int
            if (dot < 0) {
                rawDigits = unsigned
                rawScale = 0
            } else {
                rawDigits = unsigned.substring(0, dot) + unsigned.substring(dot + 1)
                rawScale = unsigned.length - dot - 1
            }
            return normalize(neg, rawDigits, rawScale)
        }

        private fun normalize(negative: Boolean, rawDigits: String, rawScale: Int): ExactDecimal {
            var d = rawDigits.trimStart('0')
            var s = rawScale
            while (s > 0 && d.endsWith('0')) {
                d = d.dropLast(1)
                s--
            }
            if (d.isEmpty()) return ZERO
            return ExactDecimal(negative = negative, digits = d, scale = s)
        }

        private fun compareMagnitude(a: ExactDecimal, b: ExactDecimal): Int {
            val targetScale = maxOf(a.scale, b.scale)
            return compareUnsigned(a.scaledDigits(targetScale), b.scaledDigits(targetScale))
        }

        private fun compareUnsigned(a: String, b: String): Int {
            val la = a.trimStart('0').ifEmpty { "0" }
            val lb = b.trimStart('0').ifEmpty { "0" }
            if (la.length != lb.length) return la.length.compareTo(lb.length)
            return la.compareTo(lb)
        }

        private fun addUnsigned(a: String, b: String): String {
            var i = a.length - 1
            var j = b.length - 1
            var carry = 0
            val out = StringBuilder()
            while (i >= 0 || j >= 0 || carry > 0) {
                val da = if (i >= 0) a[i--] - '0' else 0
                val db = if (j >= 0) b[j--] - '0' else 0
                val sum = da + db + carry
                out.append((sum % 10).digitToChar())
                carry = sum / 10
            }
            return out.reverse().toString()
        }

        /** Assumes unsigned {@code a >= b}. */
        private fun subtractUnsigned(a: String, b: String): String {
            var i = a.length - 1
            var j = b.length - 1
            var borrow = 0
            val out = StringBuilder()
            while (i >= 0) {
                val da = (a[i--] - '0') - borrow
                val db = if (j >= 0) b[j--] - '0' else 0
                val diff = if (da < db) {
                    borrow = 1
                    da + 10 - db
                } else {
                    borrow = 0
                    da - db
                }
                out.append(diff.digitToChar())
            }
            return out.reverse().toString().trimStart('0').ifEmpty { "0" }
        }
    }
}
