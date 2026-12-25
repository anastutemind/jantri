package com.anaskhan.jantri.core

/** The reading rules marked in colour. */
enum class TajweedRule(val label: String, val detail: String) {
    GHUNNAH("Ghunnah", "Hum through the nose for two counts"),
    IKHFA("Ikhfa", "Hide the noon or meem, with a light hum"),
    IDGHAM("Idgham", "Merge into the next letter"),
    IQLAB("Iqlab", "Turn the noon into a meem"),
    QALQALAH("Qalqalah", "Bounce the letter"),
    MADD("Madd", "Stretch the vowel longer"),
}

/** A stretch of the text, start to end, that a rule applies to. */
data class TajweedSpan(val start: Int, val end: Int, val rule: TajweedRule)

/** Works out the colours from fully vowelled Arabic. It reads letters and marks, not meaning. */
object Tajweed {
    private const val SHADDA = '\u0651'
    private const val SUKOON = '\u0652'
    private const val FATHA = '\u064E'
    private const val DAMMA = '\u064F'
    private const val KASRA = '\u0650'
    private const val TANWEEN = "\u064B\u064C\u064D"
    private const val HIDING = "تثجدذزسشصضطظفقك"
    private const val BOUNCING = "قطبجد"
    private const val HAMZA = "ءأإؤئ"

    private class Letter(val start: Int, val end: Int, val base: Char, val marks: String, val word: Int) {
        val still get() = SUKOON in marks
        val doubled get() = SHADDA in marks
        val nunated get() = marks.any { it in TANWEEN }
        /** Written but not said: the seat of a tanween, or a joining alif. */
        val bare get() = marks.isEmpty()
    }

    private fun isMark(c: Char) = c in '\u064B'..'\u065F' || c == '\u0670'

    fun spans(text: String): List<TajweedSpan> {
        val letters = ArrayList<Letter>()
        var i = 0; var word = 0
        while (i < text.length) {
            val c = text[i]
            if (!c.isLetter()) { if (c.isWhitespace()) word++; i++; continue }
            var j = i + 1
            while (j < text.length && isMark(text[j])) j++
            letters += Letter(i, j, c, text.substring(i + 1, j), word)
            i = j
        }
        val out = ArrayList<TajweedSpan>()
        letters.forEachIndexed { k, l ->
            val before = letters.getOrNull(k - 1)?.takeIf { it.word == l.word }
            val rule = ruleFor(letters, k, l, before) ?: return@forEachIndexed
            out += TajweedSpan(l.start, l.end, rule)
        }
        return out
    }

    private fun ruleFor(all: List<Letter>, k: Int, l: Letter, before: Letter?): TajweedRule? {
        var n = all.getOrNull(k + 1)
        // The alif under a tanween is only its seat.
        if (l.nunated && n != null && n.word == l.word && n.base in "اى") n = all.getOrNull(k + 2)
        val apart = n != null && n.word != l.word
        if (l.nunated || (l.base == 'ن' && l.still)) when (n?.base) {
            null -> {}
            'ب' -> return TajweedRule.IQLAB
            in HIDING -> return TajweedRule.IKHFA
            // Inside one word, as in dunya, the noon is said clearly.
            in "ينمولر" -> if (apart) return TajweedRule.IDGHAM
        }
        if (l.base == 'م' && l.still) when (n?.base) {
            'ب' -> return TajweedRule.IKHFA
            'م' -> return TajweedRule.IDGHAM
        }
        if (l.base in "نم" && l.doubled) return TajweedRule.GHUNNAH
        if (l.base in BOUNCING && (l.still || n == null)) return TajweedRule.QALQALAH
        val long = l.bare && before != null && when (l.base) {
            'ا', 'ى' -> FATHA in before.marks
            'و' -> DAMMA in before.marks
            'ي' -> KASRA in before.marks
            else -> false
        }
        if (long && n != null && (n.base in HAMZA || (!apart && n.doubled))) return TajweedRule.MADD
        return null
    }
}
