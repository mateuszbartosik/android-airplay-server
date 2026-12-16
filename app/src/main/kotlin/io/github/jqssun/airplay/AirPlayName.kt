package io.github.jqssun.airplay

import java.text.Normalizer

/**
 * Receiver names as the iPhone will accept them. A name with Polish letters ("Pokój dzienny")
 * registers fine over mDNS but never shows up in the iPhone's list, so everything is folded
 * to printable ASCII: diacritics are dropped, letters without a decomposition are spelled out.
 */
object AirPlayName {
    const val FALLBACK = "AirPlay TV"
    private const val MAX_LEN = 48

    private val SPELLED = mapOf(
        'ł' to "l", 'Ł' to "L", 'ß' to "ss", 'æ' to "ae", 'Æ' to "AE", 'ø' to "o", 'Ø' to "O",
        'œ' to "oe", 'Œ' to "OE", 'đ' to "d", 'Đ' to "D", 'ð' to "d", 'Ð' to "D", 'þ' to "th",
        'Þ' to "Th", 'ı' to "i", 'ħ' to "h", 'Ħ' to "H", '’' to "'", '‘' to "'", '“' to "\"",
        '”' to "\"", '–' to "-", '—' to "-",
    )

    fun sanitize(name: String): String {
        val spelled = buildString(name.length) { name.forEach { c -> append(SPELLED[c] ?: c) } }
        return Normalizer.normalize(spelled, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^\\x20-\\x7E]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_LEN)
            .trim()
            .ifEmpty { FALLBACK }
    }

    fun isClean(name: String): Boolean = sanitize(name) == name
}
