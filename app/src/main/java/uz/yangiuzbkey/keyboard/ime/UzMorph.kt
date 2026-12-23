package uz.yangiuzbkey.keyboard.ime

import uz.yangiuzbkey.keyboard.util.Transliterator

/**
 * Uzbek adds many endings to one stem (kitob → kitoblarimizdagilar), more than any
 * word list can hold. This recognises "known stem + endings" so that correct words
 * are not mistaken for typos.
 */
class UzMorph(script: String) {
    private val suffixes: List<String> = SUFFIXES.map {
        when (script) {
            Transliterator.CYRL -> Transliterator.latToCyr("a$it").drop(1)
            Transliterator.NEW -> Transliterator.latToNew(it)
            else -> it
        }
    }.distinct()

    /** True when removing up to [depth] endings from [word] leaves a known stem. */
    fun isInflected(word: String, depth: Int = 4, isStem: (String) -> Boolean): Boolean {
        if (depth == 0) return false
        for (s in suffixes) {
            if (word.length - s.length < MIN_STEM || !word.endsWith(s)) continue
            val stem = word.dropLast(s.length)
            if (isStem(stem) || isInflected(stem, depth - 1, isStem)) return true
        }
        return false
    }

    companion object {
        private const val MIN_STEM = 3
        fun forLanguage(id: String): UzMorph? = when (id) {
            "uz_new" -> UzMorph(Transliterator.NEW)
            "uz_latn" -> UzMorph(Transliterator.LATN)
            "uz_cyrl" -> UzMorph(Transliterator.CYRL)
            else -> null
        }

        private val SUFFIXES = listOf(
            // plural, possessive, case
            "lar", "im", "ing", "i", "si", "imiz", "ingiz", "m", "ng", "miz", "ngiz",
            "ni", "ning", "ga", "ka", "qa", "da", "dan", "gacha", "dagi", "niki",
            // person endings and particles
            "man", "san", "siz", "sizlar", "mi", "misiz", "dir", "chi", "ku", "dek", "day",
            // verbs
            "moq", "ma", "di", "dim", "ding", "dik", "dingiz", "dilar", "gan", "kan", "qan", "ib", "b",
            "sa", "sam", "sang", "sak", "sangiz", "salar", "yap", "yapti", "moqda", "moqchi",
            "a", "y", "ay", "ish", "sh", "ganda", "guncha", "gach", "adi", "ydi",
            // derivation
            "lik", "li", "siz", "chilik", "roq", "cha",
        )
    }
}
