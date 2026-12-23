package uz.yangiuzbkey.keyboard.util

/** Small text helpers without Android dependencies, so they can be unit tested. */
object TextOps {
    /** Index in [text] where the last [words] words (with the spaces after them) start. */
    fun wordsStart(text: String, words: Int): Int {
        var i = text.length
        var n = 0
        while (n < words && i > 0) {
            while (i > 0 && text[i - 1].isWhitespace()) i--
            while (i > 0 && !text[i - 1].isWhitespace()) i--
            n++
        }
        return i
    }

    /**
     * Form used to compare search queries: Latin 1995, lower case, no apostrophes,
     * so "yurak", "юрак" and "oʻyin" / "öyin" / "oyin" all meet.
     */
    fun searchKey(s: String): String =
        Transliterator.toLatin(s).lowercase().filter { it != 'ʻ' && it != 'ʼ' && it != '\'' && it != '’' && it != '‘' && it != '`' }
            .trim()
}
